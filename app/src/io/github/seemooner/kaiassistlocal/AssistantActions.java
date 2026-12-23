package io.github.seemooner.kaiassistlocal;

/** A single process-wide budget. Reserve before dispatch, including failed calls. */
final class AssistantActions {
    private long last = -1, duration;

    synchronized boolean voice(long nowMs,boolean allowed) {
        return reserve(nowMs,allowed,3000);
    }

    synchronized boolean circle(long nowMs,boolean allowed) {
        return reserve(nowMs,allowed,2000);
    }

    synchronized boolean ready(long now) {
        return now >= 0 && (last < 0 || (now >= last && now-last >= duration));
    }

    private boolean reserve(long now,boolean allowed,long window) {
        if (!allowed || !ready(now)) return false;
        last = now;
        duration = window;
        return true;
    }
}
