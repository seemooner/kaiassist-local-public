package io.github.seemooner.kaiassistlocal;

/** Pure policy governing temporary single-snapshot photo access. */
final class PhotoAccess {
    static final long TTL_MS = 120000L;

    static boolean alive(long bornMs, long nowMs) {
        return bornMs >= 0 && nowMs >= bornMs && nowMs - bornMs < TTL_MS;
    }

    static boolean allowMode(String mode) {
        return "r".equals(mode);
    }

    static boolean allowed(boolean sameUri, boolean activeMatches, long bornMs, long nowMs,
                           boolean selfUid, boolean geminiTrusted, boolean googleTrusted) {
        return sameUri && activeMatches && alive(bornMs, nowMs)
                && (selfUid || geminiTrusted || googleTrusted);
    }
}
