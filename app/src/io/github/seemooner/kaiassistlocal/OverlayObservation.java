package io.github.seemooner.kaiassistlocal;

/** Main thread only. One recent observation, never an assertion of service health. */
final class OverlayObservation {
    enum State { NONE, REJECTED, PENDING, UNCONFIRMED, OBSERVED }
    private static final long WINDOW = 5000, RETAIN = 120000;
    private long start, uptime;
    private State state = State.NONE;

    void clear() { state = State.NONE; }

    void record(boolean accepted,long elapsed,long up) {
        start = elapsed;
        uptime = up;
        state = accepted ? State.PENDING : State.REJECTED;
    }

    State read(long now) {
        if (now < start || now-start >= RETAIN) clear();
        else if (state == State.PENDING && now-start >= WINDOW) state = State.UNCONFIRMED;
        return state;
    }

    void observe(long elapsed,long up,long event,int window,String pkg,String cls) {
        if (read(elapsed) != State.PENDING || window < 0 || event < uptime || event > up
                || up-event > 500 || up-uptime >= WINDOW) return;
        if (MicWindow.floaty(pkg,cls)) state = State.OBSERVED;
    }
}
