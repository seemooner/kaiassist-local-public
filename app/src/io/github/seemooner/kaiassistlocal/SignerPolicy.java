package io.github.seemooner.kaiassistlocal;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Checks caller-supplied current signer digests against the exact package's pins. */
public final class SignerPolicy {
    private static final Pattern SHA256 = Pattern.compile("[0-9A-Fa-f]{64}");

    private SignerPolicy() {}

    public static boolean trusted(String pkg, Map<String, Set<String>> pins, Set<String> current) {
        if (pkg == null || pkg.trim().isEmpty() || pins == null || current == null || current.isEmpty()) {
            return false;
        }
        Set<String> configured = null;
        // Map comparators need not implement String.equals, so test the stored key directly.
        for (Map.Entry<String, Set<String>> entry : pins.entrySet()) {
            if (pkg.equals(entry.getKey())) {
                configured = entry.getValue();
                break;
            }
        }
        if (configured == null || configured.isEmpty()) return false;
        Set<String> normalized = new HashSet<>();
        for (String pin : configured) {
            if (!valid(pin)) return false;
            normalized.add(pin.toLowerCase(Locale.ROOT));
        }
        for (String signer : current) {
            if (!valid(signer) || !normalized.contains(signer.toLowerCase(Locale.ROOT))) return false;
        }
        return true;
    }

    // Input must come from the platform-verified SigningInfo for this exact package.
    static boolean googleRotation(String pkg,String current,java.util.List<String> history) {
        if (!"com.google.android.googlequicksearchbox".equals(pkg) || !valid(current)
                || history == null || history.size()<2) return false;
        String target = current.toLowerCase(Locale.ROOT);
        String last = history.get(history.size()-1);
        if (!valid(last) || !target.equals(last.toLowerCase(Locale.ROOT))) return false;
        boolean pinned = false;
        Set<String> seen = new HashSet<>();
        for (String entry : history) {
            if (!valid(entry)) return false;
            String normalized = entry.toLowerCase(Locale.ROOT);
            if (!seen.add(normalized)) return false;
            if (PublishedPins.ALL.get(pkg).contains(normalized)) pinned = true;
        }
        return pinned;
    }

    private static boolean valid(String digest) {
        return digest != null && SHA256.matcher(digest).matches();
    }
}
