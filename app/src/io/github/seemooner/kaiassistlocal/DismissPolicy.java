package io.github.seemooner.kaiassistlocal;

import java.util.Set;

/** Pure policy for comparing a recognized assistant overlay with the current window snapshot. */
public final class DismissPolicy {
    private static final long MAX_AGE_MS = 150L;
    // Mirror TriggerGate's private package allowlist without evaluating its cooldown.
    private static final Set<String> ALLOWED_PACKAGES = Set.of(
            "com.vivo.ai.copilot",
            "com.vivo.agent",
            "com.vivo.ai.base.copilot",
            "com.vivo.ai.copilot.shortcut.component"
    );

    private DismissPolicy() {}

    static boolean singleBack(int expected,int actual,String pkg,int focused,boolean fullSystem,long age) {
        return expected >= 0 && actual == expected && "com.vivo.ai.copilot".equals(pkg)
                && focused == 1 && fullSystem && age >= 720 && age <= 1100;
    }

    static final String BACKDROP = "com.vivo.ai.copilot:id/assistant_root";

    static boolean backdrop(String id,String cls,String pkg,int expected,int actual,long age,
                            boolean unique,boolean ready,boolean full) {
        return unique && ready && full && expected >= 0 && expected == actual
                && age >= 0 && age <= 450 && BACKDROP.equals(id)
                && CopilotPanel.candidate(pkg,cls);
    }

    public static boolean allow(String triggerPkg, int triggerWindow, String activePkg,
                                int activeWindow, long ageMs, boolean confirmedOverlay,
                                boolean unlocked, boolean allowed) {
        return confirmedOverlay && unlocked && allowed
                && ageMs >= 0L && ageMs <= MAX_AGE_MS
                && triggerWindow >= 0 && triggerWindow == activeWindow
                && triggerPkg != null && triggerPkg.equals(activePkg)
                && ALLOWED_PACKAGES.contains(triggerPkg);
    }
}
