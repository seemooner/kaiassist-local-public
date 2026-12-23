package io.github.seemooner.kaiassistlocal;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Classifies caller-supplied snapshots only; does not inspect or launch windows. */
public final class VtouchPolicy {
    private static final String PACKAGE = "com.vivo.vtouch";
    private static final String PREFIX = PACKAGE + ".";
    private static final Pattern CLASS_SUFFIX = Pattern.compile(
            "[A-Za-z_$][A-Za-z0-9_$]*(?:\\.[A-Za-z_$][A-Za-z0-9_$]*)*");
    // A conservative fallback, not a way to identify classes on an actual firmware build.
    private static final String[] DENIED_MARKERS = {
        "camera", "scan", "barcode", "qr", "permission", "setting", "tutorial", "onboard", "guide"
    };

    private VtouchPolicy() {}

    public static boolean allow(String pkg, String cls, Set<String> confirmedClasses,
                                boolean enabled, boolean unlocked, boolean blocked) {
        if (!enabled || !unlocked || blocked || !PACKAGE.equals(pkg) || cls == null || cls.length() > 255
                || !cls.startsWith(PREFIX) || confirmedClasses == null || confirmedClasses.isEmpty()) {
            return false;
        }
        String suffix = cls.substring(PREFIX.length());
        if (!CLASS_SUFFIX.matcher(suffix).matches()) return false;
        String folded = suffix.toLowerCase(Locale.ROOT);
        for (String marker : DENIED_MARKERS) {
            if (folded.contains(marker)) return false;
        }
        for (String confirmed : confirmedClasses) {
            if (cls.equals(confirmed)) return true;
        }
        return false;
    }
}
