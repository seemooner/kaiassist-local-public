package io.github.seemooner.kaiassistlocal;

final class RecoveryPolicy {
    enum Boot { NONE, RECORD, PAUSE }
    enum Link { OFF, CONNECTED, UNKNOWN, DISABLED, WAITING }

    static Boot boot(int previous,int current,boolean resume) {
        if (current < 0 || current == previous) return Boot.NONE;
        return previous < 0 || resume ? Boot.RECORD : Boot.PAUSE;
    }

    // An unverified cold start cannot establish that a saved session is from this boot.
    static boolean unverified(boolean first,int previous,int current,boolean resume,boolean on) {
        return first && on && !resume && (previous < 0 || current < 0);
    }

    static Link link(boolean on,boolean connected,Boolean enabled) {
        if (!on) return Link.OFF;
        if (connected) return Link.CONNECTED;
        if (enabled == null) return Link.UNKNOWN;
        return enabled ? Link.WAITING : Link.DISABLED;
    }
}
