package io.github.seemooner.kaiassistlocal;

import java.util.Locale;
import java.util.regex.Pattern;

/** Validates metadata only; does not resolve providers or touch a URI. */
public final class ShareInputPolicy {
    private static final String SEND = "android.intent.action.SEND";
    private static final String APP = "io.github.seemooner.kaiassistlocal";
    private static final Pattern AUTHORITY = Pattern.compile("[A-Za-z0-9_][A-Za-z0-9_-]*(?:\\.[A-Za-z0-9_][A-Za-z0-9_-]*)*");
    // Require an explicit image subtype, without wildcards or parameters.
    private static final Pattern IMAGE_MIME = Pattern.compile("image/[A-Za-z0-9][A-Za-z0-9!#$&^_.+-]{0,126}", Pattern.CASE_INSENSITIVE);

    private ShareInputPolicy() {}

    /**
     * The caller must pass true only for a read-only grant; this method cannot inspect
     * Android grant flags, prove provider identity, or verify file bytes.
     */
    public static boolean allow(String action, String scheme, String authority, String mime,
                                boolean readGrant, int imageCount) {
        return imageCount == 1 && readGrant && SEND.equals(action) && "content".equals(scheme)
                && authority != null && authority.length() <= 255 && AUTHORITY.matcher(authority).matches()
                && !authority.toLowerCase(Locale.ROOT).startsWith(APP)
                && mime != null && IMAGE_MIME.matcher(mime).matches();
    }
}
