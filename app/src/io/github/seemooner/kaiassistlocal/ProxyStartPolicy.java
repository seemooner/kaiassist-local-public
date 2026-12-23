package io.github.seemooner.kaiassistlocal;

/** Process-local. A visible tunnel is evidence of a transition, not of who disconnected it. */
final class ProxyStartPolicy {
    private long last = -1, seenAt = -1;
    private boolean accepting, early;

    synchronized void observed(long issued,long nowMs) {
        if (accepting && last == issued && nowMs > last && nowMs-last <= 7500L)
            seenAt = Math.max(seenAt,nowMs);
    }

    synchronized void invalidate() {
        accepting = false;
        seenAt = -1;
    }

    synchronized boolean claim(long nowMs, boolean enabled, boolean trusted, boolean unlocked,
                               boolean online, boolean vpnVisible, boolean known) {
        if (!enabled || !trusted || !unlocked || !online || vpnVisible || !known || nowMs < 0)
            return false;
        if (last >= 0 && nowMs < last) return false;
        boolean expedited = last >= 0 && nowMs-last < 30000L;
        if (expedited && (early || seenAt < 0 || nowMs-last < 8000L)) return false;
        last = nowMs;
        early = expedited;
        accepting = !early;
        seenAt = -1;
        return true;
    }
}
