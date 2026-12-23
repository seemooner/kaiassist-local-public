package io.github.seemooner.kaiassistlocal;

/** Main-thread configuration generation. Never retries an assistant action. */
final class BridgeSession {
    private Object generation;
    private int failures;
    private long since = -1;

    Object begin() {
        since = -1;
        failures = 0;
        return generation = new Object();
    }

    boolean current(Object id) { return id != null && generation == id; }

    int retry(Object id) {
        if (!current(id) || since >= 0 || failures >= 2) return -1;
        return ++failures == 1 ? 250 : 1000;
    }

    boolean ready(Object id,long uptime) {
        if (!current(id) || uptime < 0 || since >= 0) return false;
        since = uptime;
        return true;
    }

    boolean accepts(long eventTime) { return since >= 0 && eventTime >= since; }
    void end() { generation = null; since = -1; }
}
