package io.github.seemooner.kaiassistlocal;

/** Use elapsedRealtime for both methods. Arm only on an accepted launch. */
public final class MicPolicy {
    private static final long WINDOW_MS = 3000;
    private long armedAt = -1;
    private long lastSeen = -1;

    public synchronized void arm(long nowMs) {
        if (nowMs < 0 || nowMs < lastSeen) {
            armedAt = -1;
            return;
        }
        armedAt = lastSeen = nowMs;
    }

    public synchronized boolean tryConsume(long nowMs, String pkg, String description,
                                            boolean clickable, boolean enabled) {
        if (armedAt < 0) return false;
        if (nowMs < lastSeen || nowMs - armedAt > WINDOW_MS) {
            armedAt = -1;
            return false;
        }
        lastSeen = nowMs;
        if (!clickable || !enabled) return false;
        if (!"com.google.android.googlequicksearchbox".equals(pkg)
                && !"com.google.android.apps.bard".equals(pkg)) return false;
        if (!"麦克风".equals(description) && !"语音输入".equals(description)
                && !"Microphone".equalsIgnoreCase(description)
                && !"Voice input".equalsIgnoreCase(description)) return false;

        // Consume before dispatch, even if the Android click later fails.
        armedAt = -1;
        return true;
    }
}
