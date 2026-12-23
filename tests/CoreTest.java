package io.github.seemooner.kaiassistlocal;
public final class CoreTest {
    public static void main(String[] args) {
        assert OriginTriggers.isVoiceWakeupCopilotTrigger(4000,1000,0,false,null);
        assert !OriginTriggers.isVoiceWakeupCopilotTrigger(4001,1000,0,false,null);
        assert OriginTriggers.isVoiceWakeupCopilotTrigger(4500,0,1000,true,null);
        assert !OriginTriggers.isVoiceWakeupCopilotTrigger(4500,0,1000,false,null);
        assert OriginTriggers.isVoiceWakeupCopilotTrigger(1,0,0,false,"VoiceWakeup");
        assert PowerButtonCycleHelper.isGenericPowerDialogPackage("com.android.systemui");
        assert !PowerButtonCycleHelper.isGenericPowerDialogPackage("com.vivo.ai.copilot");
        System.out.println("7 trigger checks passed");
    }
}
