package io.github.seemooner.kaiassistlocal;

import java.util.Set;
import java.util.regex.Pattern;

/** Applies a local blocklist to a caller-provided foreground app ID. */
public final class BlockedApps {
    // Require two or more ASCII segments, each starting with a letter.
    private static final Pattern PACKAGE = Pattern.compile(
            "[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+");

    private BlockedApps() {}

    static boolean valid(String name) {
        return name != null && name.length() <= 255 && PACKAGE.matcher(name).matches();
    }

    public static boolean blocks(Set<String> configured, String foreground) {
        if (configured == null || configured.isEmpty()) return false;
        if (!valid(foreground)) return true;
        for (String entry : configured) {
            if (foreground.equals(entry)) return true;
        }
        return false;
    }
}
