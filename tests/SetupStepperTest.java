package io.github.seemooner.kaiassistlocal;

public final class SetupStepperTest {
    private static int checks;

    private static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        // 1. Fresh unconfigured state: Google not default, accessibility off, master off
        SetupStepper.Snapshot s1 = SetupStepper.evaluate(false, false, false, false, false,
                false, false, false, OverlayObservation.State.NONE, true);
        check(!s1.configured && !s1.guideCollapsedByDefault && s1.showFirstRunHint, "unconfigured flags");
        check(s1.primaryAction == SetupStepper.PrimaryAction.OPEN_ASSISTANT_SETTINGS, "assistant first");
        check(s1.steps[1].state == SetupStepper.StepState.ACTIVE, "step 1 active");

        // 2. Google selected, accessibility missing
        SetupStepper.Snapshot s2 = SetupStepper.evaluate(false, false, false, false, false,
                false, true, false, OverlayObservation.State.NONE, true);
        check(s2.primaryAction == SetupStepper.PrimaryAction.OPEN_ACCESSIBILITY, "acc next");
        check(s2.steps[2].state == SetupStepper.StepState.ACTIVE, "step 2 active");

        // 3. Google selected, accessibility enabled in settings but waiting for connection
        SetupStepper.Snapshot s3 = SetupStepper.evaluate(false, false, false, false, true,
                false, true, false, OverlayObservation.State.NONE, true);
        check(s3.primaryAction == SetupStepper.PrimaryAction.OPEN_DIAGNOSTICS, "waiting diagnostics");
        check(s3.bridgeLine.contains("等待系统连接"), "waiting line");

        // 4. Connected but master off, even if accFailed=true -> must NOT flap to RETRY_CONFIG
        SetupStepper.Snapshot s4 = SetupStepper.evaluate(false, true, false, true, true,
                false, true, false, OverlayObservation.State.NONE, true);
        check(s4.primaryAction == SetupStepper.PrimaryAction.ENABLE_BRIDGE, "master off never retries config");
        check(s4.tone == SetupStepper.Tone.NEUTRAL, "master off neutral tone");
        check(s4.steps[3].state == SetupStepper.StepState.ACTIVE, "step 3 active");

        // 5. Ready state: guide collapses by default, first-run hint hidden, CTA tests overlay
        SetupStepper.Snapshot s5 = SetupStepper.evaluate(true, true, false, false, true,
                false, true, false, OverlayObservation.State.NONE, true);
        check(s5.configured && s5.guideCollapsedByDefault && !s5.showFirstRunHint, "ready flags");
        check(s5.tone == SetupStepper.Tone.READY, "ready tone");
        check(s5.primaryAction == SetupStepper.PrimaryAction.TEST_OVERLAY, "ready CTA tests overlay");

        // 6. Ready but overlay unconfirmed -> error tone & diagnostics CTA
        SetupStepper.Snapshot s6 = SetupStepper.evaluate(true, true, false, false, true,
                false, true, false, OverlayObservation.State.UNCONFIRMED, true);
        check(s6.configured && s6.guideCollapsedByDefault, "still configured when overlay unconfirmed");
        check(s6.tone == SetupStepper.Tone.ERROR, "unconfirmed tone error");
        check(s6.primaryAction == SetupStepper.PrimaryAction.OPEN_DIAGNOSTICS, "unconfirmed CTA diagnostics");
        check(s6.steps[4].state == SetupStepper.StepState.ERROR, "step 4 error");

        // 7. Master on + config failed -> RETRY_CONFIG
        SetupStepper.Snapshot s7 = SetupStepper.evaluate(true, false, false, true, true,
                false, true, false, OverlayObservation.State.NONE, true);
        check(s7.tone == SetupStepper.Tone.ERROR, "failed tone");
        check(s7.primaryAction == SetupStepper.PrimaryAction.RETRY_CONFIG, "failed CTA retry");
        check(s7.steps[2].state == SetupStepper.StepState.ERROR && s7.steps[3].state == SetupStepper.StepState.ERROR, "steps 2 & 3 error");

        // 8. Master on + Google blocked -> OPEN_BLOCKED
        SetupStepper.Snapshot s8 = SetupStepper.evaluate(true, true, false, false, true,
                false, true, true, OverlayObservation.State.NONE, true);
        check(!s8.configured && s8.tone == SetupStepper.Tone.ERROR, "blocked error");
        check(s8.primaryAction == SetupStepper.PrimaryAction.OPEN_BLOCKED, "blocked CTA");
        check(s8.steps[1].state == SetupStepper.StepState.ERROR, "step 1 error when blocked");

        // 9. ChatGPT mode ignores Google default / blocked / overlay state
        SetupStepper.Snapshot s9 = SetupStepper.evaluate(true, true, false, false, true,
                true, false, true, OverlayObservation.State.REJECTED, true);
        check(s9.configured && s9.guideCollapsedByDefault && s9.tone == SetupStepper.Tone.READY, "chatgpt ignores google checks");
        check(s9.primaryAction == SetupStepper.PrimaryAction.OPEN_CHATGPT, "chatgpt CTA");
        for (SetupStepper.Step st : s9.steps) {
            check(st.state == SetupStepper.StepState.DONE, "chatgpt all steps done");
        }

        // 10. Non-supported overlay device falls back to diagnostics CTA when configured
        SetupStepper.Snapshot s10 = SetupStepper.evaluate(true, true, false, false, true,
                false, true, false, OverlayObservation.State.NONE, false);
        check(s10.configured && s10.primaryAction == SetupStepper.PrimaryAction.OPEN_DIAGNOSTICS, "unsupported overlay CTA");

        System.out.println("SetupStepperTest: " + checks + " checks passed");
    }
}
