package io.github.seemooner.kaiassistlocal;

/** Pure state machine bounding post-unlock pill recovery attempts. */
final class PillRecovery {
    static final long WINDOW_MS = 2000L;
    static final long FIRST_RETRY_MS = 250L;
    static final long SECOND_RETRY_MS = 1000L;

    private long started = -1;
    private boolean eventPending;

    void start(long nowMs) {
        clear();
        if (nowMs < 0) return;
        started = nowMs;
        eventPending = true;
    }

    boolean active(long nowMs) {
        if (started < 0 || nowMs < started || nowMs - started >= WINDOW_MS) {
            clear();
            return false;
        }
        return true;
    }

    boolean consumeWindowEvent(long nowMs, boolean visible) {
        if (!active(nowMs) || !eventPending || !visible) return false;
        eventPending = false;
        return true;
    }

    void clear() {
        started = -1;
        eventPending = false;
    }
}
