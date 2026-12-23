package io.github.seemooner.kaiassistlocal;
import java.util.Locale;
final class OriginTriggers {
    public static boolean isVoiceWakeupCopilotTrigger(
            long nowMs,
            long lastVoiceWakeupSignalMs,
            long lastLockedScreenOnMs,
            boolean keyguardLocked,
            String cls) {
        if (lastVoiceWakeupSignalMs != 0L && (nowMs - lastVoiceWakeupSignalMs) >= 0L
                && (nowMs - lastVoiceWakeupSignalMs) <= 3000L) {
            return true;
        }
        if (keyguardLocked && lastLockedScreenOnMs != 0L && (nowMs - lastLockedScreenOnMs) >= 0L
                && (nowMs - lastLockedScreenOnMs) <= 3500L) {
            return true;
        }
        if (cls != null && !cls.isEmpty()) {
            String low = cls.toLowerCase(Locale.ROOT);
            if (low.contains("voicewakeup") || low.contains("audiowakeup")
                    || low.contains("farfield") || low.contains("wakeupdialog")) {
                return true;
            }
        }
        return false;
}
}
