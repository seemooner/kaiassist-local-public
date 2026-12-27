package io.github.seemooner.kaiassistlocal;

/** Main thread only. Timeout and provider completion compete for the same ticket. */
public final class LaunchTicket {
    public static final long MAX_AGE_MS = 600L;
    private long nextId, activeId, startedAtMs;
    private CircleSourcePolicy.Entry activeEntry;
    private boolean activeConfirmed;

    public long begin(long nowMs) {
        return begin(nowMs, null, false);
    }

    public long begin(long nowMs, CircleSourcePolicy.Entry entry, boolean confirmedOnce) {
        nextId = nextId == Long.MAX_VALUE ? 1L : nextId + 1L;
        activeId = nextId;
        startedAtMs = nowMs;
        activeEntry = entry;
        activeConfirmed = confirmedOnce;
        return activeId;
    }

    boolean current(long id, long nowMs) {
        return current(id, nowMs, MAX_AGE_MS);
    }

    boolean current(long id, long nowMs, long maxAgeMs) {
        return maxAgeMs >= 0 && id > 0 && id == activeId && startedAtMs >= 0
                && nowMs >= startedAtMs && nowMs - startedAtMs <= maxAgeMs;
    }

    boolean current(long id, long nowMs, CircleSourcePolicy.Entry expectedEntry, boolean requireConfirmed) {
        return current(id, nowMs, expectedEntry, requireConfirmed, MAX_AGE_MS);
    }

    boolean current(long id, long nowMs, CircleSourcePolicy.Entry expectedEntry,
                    boolean requireConfirmed, long maxAgeMs) {
        return current(id, nowMs, maxAgeMs) && expectedEntry != null && expectedEntry == activeEntry
                && (!requireConfirmed || activeConfirmed);
    }

    public boolean consume(long id, long nowMs, boolean allowed) {
        if (id <= 0 || id != activeId) return false;
        boolean accepted = allowed && current(id, nowMs, MAX_AGE_MS);
        activeId = 0;
        activeEntry = null;
        activeConfirmed = false;
        return accepted;
    }

    public boolean consume(long id, long nowMs, CircleSourcePolicy.Entry expectedEntry,
                           boolean requireConfirmed, boolean allowed) {
        return consume(id, nowMs, expectedEntry, requireConfirmed, allowed, MAX_AGE_MS);
    }

    public boolean consume(long id, long nowMs, CircleSourcePolicy.Entry expectedEntry,
                           boolean requireConfirmed, boolean allowed, long maxAgeMs) {
        if (id <= 0 || id != activeId) return false;
        boolean accepted = allowed && current(id, nowMs, expectedEntry, requireConfirmed, maxAgeMs);
        activeId = 0;
        activeEntry = null;
        activeConfirmed = false;
        return accepted;
    }

    public void cancel() {
        activeId = 0;
        activeEntry = null;
        activeConfirmed = false;
    }
}
