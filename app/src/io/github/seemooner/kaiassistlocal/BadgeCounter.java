package io.github.seemooner.kaiassistlocal;

import java.util.HashMap;
import java.util.Map;

/** Counts active opaque keys by package without accessing notifications. */
public final class BadgeCounter {
    private final Map<String, String> active = new HashMap<>();

    public synchronized void update(String key, String pkg, boolean eligible) {
        if (!hasKey(key)) return;
        if (!eligible || !BlockedApps.valid(pkg)) {
            active.remove(key);
        } else {
            active.put(key, pkg);
        }
    }

    public synchronized void remove(String key) {
        if (hasKey(key)) active.remove(key);
    }

    public synchronized int count(String pkg) {
        if (!BlockedApps.valid(pkg)) return 0;
        int total = 0;
        for (String owner : active.values()) {
            if (pkg.equals(owner)) total++;
        }
        return total;
    }

    public synchronized void clear() {
        active.clear();
    }

    private static boolean hasKey(String key) {
        if (key == null) return false;
        for (int i = 0; i < key.length(); i++) {
            if (!Character.isWhitespace(key.charAt(i))) return true;
        }
        return false;
    }
}
