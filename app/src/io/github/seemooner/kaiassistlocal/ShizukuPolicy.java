package io.github.seemooner.kaiassistlocal;

/** Interprets caller-supplied Shizuku state without calling the service. */
public final class ShizukuPolicy {
    public enum State { UNAVAILABLE, STOPPED, DENIED, REQUESTABLE, READY }

    private ShizukuPolicy() {}

    public static State resolve(boolean installed, boolean binderAlive, boolean granted,
                                boolean canRequest) {
        if (!installed) return State.UNAVAILABLE;
        if (!binderAlive) return State.STOPPED;
        if (granted) return State.READY;
        return canRequest ? State.REQUESTABLE : State.DENIED;
    }

    public static boolean shouldRequest(State state, boolean userClicked, boolean pending) {
        return state == State.REQUESTABLE && userClicked && !pending;
    }
}
