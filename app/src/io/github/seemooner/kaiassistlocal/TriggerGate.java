package io.github.seemooner.kaiassistlocal;

import java.util.Set;

public final class TriggerGate {

    public static final long COOLDOWN_MS = 1200L;

    private static final Set<String> ALLOWED_PACKAGES = Set.of(
            "com.vivo.ai.copilot",
            "com.vivo.agent",
            "com.vivo.ai.base.copilot",
            "com.vivo.ai.copilot.shortcut.component"
    );

    static boolean accepts(String pkg) { return pkg != null && ALLOWED_PACKAGES.contains(pkg); }

    private long lastAllowedMs = -1L;

    public synchronized boolean allow(long elapsedMs, String pkg, boolean enabled, boolean blocked) {
        if (!enabled || blocked || elapsedMs < 0L || !accepts(pkg)) {
            return false;
        }
        if (lastAllowedMs >= 0L) {
            if (elapsedMs < lastAllowedMs) {
                return false;
            }
            if (elapsedMs - lastAllowedMs < COOLDOWN_MS) {
                return false;
            }
        }
        lastAllowedMs = elapsedMs;
        return true;
    }
}
