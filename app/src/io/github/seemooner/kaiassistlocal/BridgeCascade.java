package io.github.seemooner.kaiassistlocal;

/** Shared cascade rules so Home, settings, Quick Settings tile, monitor, and boot never drift. */
final class BridgeCascade {
    interface Writer {
        void putBoolean(String key, boolean value);
        void remove(String key);
        void setDoublePowerEnabled(boolean enabled);
    }

    private BridgeCascade() {}

    /** Turning bridge on never auto-revives mic, vtouch, or pill. Turning off preserves circle & DoublePower. */
    static void setMaster(Writer w, boolean on) {
        w.putBoolean("on", on);
        if (!on) {
            clearBridgeSubToggles(w);
        }
    }

    /** Used by BootPolicy when pausing bridge after reboot/unverified cold start. */
    static void clearBridgeSubToggles(Writer w) {
        w.putBoolean("mic", false);
        w.putBoolean("vtouch", false);
        w.putBoolean("pill", false);
    }

    /** Turning circle on never auto-revives DoublePower, pill, or vtouch. Turning off disables all three. */
    static void setCircle(Writer w, boolean on) {
        w.putBoolean("circle", on);
        if (!on) {
            w.putBoolean("vtouch", false);
            w.putBoolean("pill", false);
            w.setDoublePowerEnabled(false);
        }
    }

    static void clearVtouchMismatch(Writer w) {
        w.remove("vtClass");
        w.remove("vtVersion");
        w.putBoolean("vtouch", false);
    }
}
