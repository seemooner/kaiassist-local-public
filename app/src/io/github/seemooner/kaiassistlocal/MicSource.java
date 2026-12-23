package io.github.seemooner.kaiassistlocal;

/** Bind a wake to its original apps. Optional mic failure cannot grant a click later. */
final class MicSource {
    private WindowGuard original;
    private boolean armed;

    boolean permits(WindowGuard current, boolean initial, boolean required, boolean sharing, boolean mic) {
        if (initial) clear();
        boolean stable = current != null && current.safe() && (initial || current.sameSource(original));
        boolean allowed = sharing ? stable && current.singleSource() && !current.hasInputMethod()
                : !required || stable;
        if (initial && allowed && stable) original = current;
        armed = allowed && !sharing && mic && stable && current.safeForMic() && (initial || armed);
        return allowed;
    }

    boolean ready() { return armed; }
    void clear() { original = null; armed = false; }
}
