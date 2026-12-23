package io.github.seemooner.kaiassistlocal;

public final class OriginWindowClassifier {
    public enum Kind { IGNORE, VOICE, POWER, PANEL }

    private static final String COPILOT_PKG = "com.vivo.ai.copilot";
    private static final String POWER_CLS = "com.vivo.ai.copilot.floating.dialog.AbstractDialog";
    private final TriggerGate gate = new TriggerGate();

    Kind panel(long now, String pkg, String cls, boolean verified) {
        return verified && CopilotPanel.candidate(pkg,cls) && gate.allow(now,pkg,true,false)
                ? Kind.PANEL : Kind.IGNORE;
    }

    public Kind classify(long now, String pkg, String cls, boolean enabled, boolean blocked) {
        if (pkg == null || cls == null) {
            return Kind.IGNORE;
        }
        boolean power = COPILOT_PKG.equals(pkg) && POWER_CLS.equals(cls);
        boolean voice = cls.equals(pkg + ".VoiceWakeupDialog") || cls.equals(pkg + ".AudioWakeupDialog");
        if (!power && !voice) {
            return Kind.IGNORE;
        }
        if (!gate.allow(now, pkg, enabled, blocked)) {
            return Kind.IGNORE;
        }
        return OriginTriggers.isVoiceWakeupCopilotTrigger(now, 0L, 0L, false, cls)
                ? Kind.VOICE : Kind.POWER;
    }
}
