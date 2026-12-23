package io.github.seemooner.kaiassistlocal;

public final class TriggerGateTest {

    private static final String PKG_COPILOT = "com.vivo.ai.copilot";
    private static final String PKG_AGENT = "com.vivo.agent";
    private static final String PKG_BASE_COPILOT = "com.vivo.ai.base.copilot";
    private static final String PKG_SHORTCUT = "com.vivo.ai.copilot.shortcut.component";

    private static int passedChecks = 0;

    private TriggerGateTest() {
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Check failed: " + message);
        }
        passedChecks++;
    }

    private static void testExactPackageMatches() {
        String[] allowed = {
                PKG_COPILOT,
                PKG_AGENT,
                PKG_BASE_COPILOT,
                PKG_SHORTCUT
        };
        for (String pkg : allowed) {
            TriggerGate gate = new TriggerGate();
            check(gate.allow(1000L, pkg, true, false), "allowed package should pass: " + pkg);
        }

        String[] rejected = {
                null,
                "",
                " ",
                "com.vivo.ai.copilot ",
                " com.vivo.ai.copilot",
                "COM.VIVO.AI.COPILOT",
                "com.vivo.ai",
                "com.vivo.ai.copilot.extra",
                "com.vivo.agent.extra",
                "com.vivo.ai.base.copilot.extra",
                "com.vivo.ai.copilot.shortcut",
                "com.vivo.ai.copilot.shortcut.component.extra",
                "com.android.systemui"
        };
        TriggerGate gate = new TriggerGate();
        for (String pkg : rejected) {
            check(!gate.allow(1000L, pkg, true, false), "unmatched package must reject: " + pkg);
        }
        check(gate.allow(1000L, PKG_COPILOT, true, false),
                "rejected packages must not consume cooldown");
    }

    private static void testDisabledAndBlocked() {
        TriggerGate gate = new TriggerGate();
        check(!gate.allow(1000L, PKG_COPILOT, false, false), "disabled must reject");
        check(!gate.allow(1000L, PKG_COPILOT, true, true), "blocked must reject");
        check(!gate.allow(1000L, PKG_COPILOT, false, true), "disabled and blocked must reject");
        check(gate.allow(1000L, PKG_COPILOT, true, false),
                "rejected disabled/blocked calls must not consume cooldown");
    }

    private static void testNegativeAndZeroTime() {
        TriggerGate gate = new TriggerGate();
        check(!gate.allow(-1L, PKG_COPILOT, true, false), "negative -1 must reject");
        check(!gate.allow(Long.MIN_VALUE, PKG_AGENT, true, false), "Long.MIN_VALUE must reject");
        check(gate.allow(0L, PKG_COPILOT, true, false), "zero elapsedMs must allow on first call");
        check(!gate.allow(0L, PKG_COPILOT, true, false), "duplicate at 0ms must reject");
        check(!gate.allow(1199L, PKG_AGENT, true, false), "1199ms after 0ms must reject");
        check(gate.allow(1200L, PKG_AGENT, true, false), "1200ms after 0ms must allow");
    }

    private static void testGlobalCooldownAndNoExtension() {
        TriggerGate gate = new TriggerGate();
        check(gate.allow(2000L, PKG_COPILOT, true, false), "initial trigger at 2000ms must allow");
        check(!gate.allow(2000L, PKG_AGENT, true, false), "same ms across packages must reject");
        check(!gate.allow(2500L, PKG_BASE_COPILOT, true, false), "500ms global cooldown must reject");
        check(!gate.allow(3000L, PKG_SHORTCUT, true, false), "1000ms global cooldown must reject");
        check(!gate.allow(3100L, PKG_COPILOT, false, false), "disabled during cooldown must reject");
        check(!gate.allow(3150L, PKG_COPILOT, true, true), "blocked during cooldown must reject");
        check(!gate.allow(3180L, "com.other.app", true, false), "other pkg during cooldown must reject");
        check(!gate.allow(3199L, PKG_SHORTCUT, true, false), "1199ms global cooldown must reject");
        check(gate.allow(3200L, PKG_SHORTCUT, true, false),
                "1200ms must allow without cooldown extension from prior rejections");
        check(!gate.allow(4399L, PKG_COPILOT, true, false), "new cooldown must last until 4400ms");
        check(gate.allow(4400L, PKG_COPILOT, true, false), "4400ms must allow");
    }

    private static void testTimeRollback() {
        TriggerGate gate = new TriggerGate();
        check(gate.allow(5000L, PKG_COPILOT, true, false), "initial trigger at 5000ms must allow");
        check(!gate.allow(4999L, PKG_COPILOT, true, false), "1ms rollback must reject");
        check(!gate.allow(3000L, PKG_AGENT, true, false), "2000ms rollback must reject");
        check(!gate.allow(0L, PKG_BASE_COPILOT, true, false), "rollback to 0ms must reject");
        check(!gate.allow(-50L, PKG_SHORTCUT, true, false), "negative after success must reject");
        check(!gate.allow(6199L, PKG_COPILOT, true, false), "still in cooldown at 6199ms");
        check(gate.allow(6200L, PKG_COPILOT, true, false),
                "rollback rejections must not alter lastAllowedMs or extend cooldown");
    }

    private static void testLongMaxBoundaryAndInstanceIsolation() {
        TriggerGate nearMax = new TriggerGate();
        check(nearMax.allow(Long.MAX_VALUE - 500L, PKG_COPILOT, true, false),
                "near Long.MAX_VALUE first trigger must allow");
        check(!nearMax.allow(Long.MAX_VALUE, PKG_AGENT, true, false),
                "500ms before Long.MAX_VALUE must reject without overflow");

        TriggerGate fullSpan = new TriggerGate();
        check(fullSpan.allow(0L, PKG_COPILOT, true, false), "0ms must allow");
        check(fullSpan.allow(Long.MAX_VALUE, PKG_AGENT, true, false),
                "Long.MAX_VALUE after 0ms must allow without overflow");

        TriggerGate gateA = new TriggerGate();
        TriggerGate gateB = new TriggerGate();
        check(gateA.allow(1000L, PKG_COPILOT, true, false), "gateA first trigger must allow");
        check(gateB.allow(1000L, PKG_COPILOT, true, false), "gateB state must be independent");
    }

    public static void main(String[] args) {
        testExactPackageMatches();
        testDisabledAndBlocked();
        testNegativeAndZeroTime();
        testGlobalCooldownAndNoExtension();
        testTimeRollback();
        testLongMaxBoundaryAndInstanceIsolation();
        System.out.println("TriggerGateTest passed: " + passedChecks + " checks");
    }
}
