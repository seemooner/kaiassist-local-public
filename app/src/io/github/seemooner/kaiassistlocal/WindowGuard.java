package io.github.seemooner.kaiassistlocal;

import java.util.*;

final class WindowGuard {
    private final Set<String> blocked;
    private final Map<Integer,String> apps = new HashMap<>();
    private boolean unsafe, blockedHit, assistantPresent, ime;

    void inputMethod() { ime = true; }
    boolean hasInputMethod() { return ime; }
    boolean safeForMic() { return !ime && singleSource(); }
    boolean blockedDetected() { return blockedHit; }
    boolean blocksOverlay(String pkg) { return pkg != null && !"android".equals(pkg) && BlockedApps.blocks(blocked,pkg); }

    WindowGuard(Set<String> blocked) { this.blocked = blocked; }

    void add(int id, String pkg) {
        if (id < 0 || !BlockedApps.valid(pkg)) {
            unsafe = true;
            return;
        }
        if (BlockedApps.blocks(blocked,pkg)) {
            blockedHit = true;
            unsafe = true;
            return;
        }
        // A browser/search window or assistant alone cannot prove the underlying app.
        if (Calibration.PKG.equals(pkg) || "com.google.android.googlequicksearchbox".equals(pkg)
                || "com.google.android.apps.bard".equals(pkg)
                || "com.vivo.ai.copilot".equals(pkg) || "com.vivo.agent".equals(pkg)
                || "com.vivo.ai.base.copilot".equals(pkg)
                || "com.vivo.ai.copilot.shortcut.component".equals(pkg)) {
            assistantPresent = true;
            return;
        }
        if (apps.put(id,pkg) != null) unsafe = true;
    }

    boolean safe() { return !unsafe && !apps.isEmpty(); }

    boolean singleSource() { return safe() && apps.size() == 1; }

    boolean safeForPill() { return !ime && singleSource() && !assistantPresent; }

    boolean sameSource(WindowGuard previous) {
        return previous != null && previous.safe() && safe() && previous.apps.equals(apps);
    }
}
