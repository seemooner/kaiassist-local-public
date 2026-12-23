package io.github.seemooner.kaiassistlocal;

public final class DismissPolicyTest {
    private static final String VIVO = "com.vivo.ai.copilot";
    private static int checks;

    private static void check(boolean expected, String trigger, int triggerWindow, String active,
                              int activeWindow, long age, boolean overlay, boolean unlocked,
                              boolean allowed) {
        assert DismissPolicy.allow(trigger, triggerWindow, active, activeWindow, age,
                overlay, unlocked, allowed) == expected : "case " + (checks + 1);
        checks++;
    }

    public static void main(String[] args) {
        if (!DismissPolicyTest.class.desiredAssertionStatus()) throw new IllegalStateException("Run with -ea");
        for (String pkg : new String[]{VIVO, "com.vivo.agent", "com.vivo.ai.base.copilot",
                "com.vivo.ai.copilot.shortcut.component"}) {
            check(true, pkg, 0, pkg, 0, 0L, true, true, true);
            check(true, pkg, Integer.MAX_VALUE, pkg, Integer.MAX_VALUE, 150L, true, true, true);
        }
        for (String pkg : new String[]{null, "", " ", "com.vivo.ai.copilot.fake",
                "com.vivo.ai.Copilot", " com.vivo.ai.copilot", "com.google.android.apps.bard"}) {
            check(false, pkg, 3, pkg, 3, 50L, true, true, true);
            check(false, pkg, 3, VIVO, 3, 50L, true, true, true);
            check(false, VIVO, 3, pkg, 3, 50L, true, true, true);
        }
        check(false, VIVO, 3, "com.vivo.agent", 3, 50L, true, true, true);
        check(false, VIVO, 3, VIVO, 4, 50L, true, true, true);
        check(false, VIVO, -1, VIVO, -1, 50L, true, true, true);
        check(false, VIVO, 3, VIVO, -1, 50L, true, true, true);
        check(false, VIVO, Integer.MIN_VALUE, VIVO, Integer.MIN_VALUE, 50L, true, true, true);
        for (long age : new long[]{Long.MIN_VALUE, -1L, 151L, Long.MAX_VALUE}) {
            check(false, VIVO, 3, VIVO, 3, age, true, true, true);
        }
        for (int flags = 0; flags < 8; flags++) {
            check(flags == 7, VIVO, 3, VIVO, 3, 75L, (flags & 1) != 0,
                    (flags & 2) != 0, (flags & 4) != 0);
        }
        System.out.println("DismissPolicy tests passed: " + checks + " checks");
    }
}
