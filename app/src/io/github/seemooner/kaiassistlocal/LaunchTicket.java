package io.github.seemooner.kaiassistlocal;

/** Main thread only. Timeout and provider completion compete for the same ticket. */
public final class LaunchTicket {
    public static final long MAX_AGE_MS = 600L;
    private long nextId, activeId, startedAtMs;

    public long begin(long nowMs) {
        nextId = nextId == Long.MAX_VALUE ? 1L : nextId + 1L;
        activeId = nextId;
        startedAtMs = nowMs;
        return activeId;
    }

    boolean current(long id,long nowMs) {
        return id > 0 && id == activeId && startedAtMs >= 0 && nowMs >= startedAtMs
                && nowMs-startedAtMs <= MAX_AGE_MS;
    }

    public boolean consume(long id, long nowMs, boolean allowed) {
        if (id <= 0 || id != activeId) return false;
        boolean accepted = allowed && current(id,nowMs);
        activeId = 0;
        return accepted;
    }

    public void cancel() { activeId = 0; }
}
