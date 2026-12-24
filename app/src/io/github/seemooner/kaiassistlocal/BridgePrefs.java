package io.github.seemooner.kaiassistlocal;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.*;

/** SharedPreferences and DoublePower facade delegating all cascades to BridgeCascade. */
final class BridgePrefs {
    private BridgePrefs() {}

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("bridge", Context.MODE_PRIVATE);
    }

    private static BridgeCascade.Writer writer(Context app, SharedPreferences.Editor editor) {
        return new BridgeCascade.Writer() {
            @Override public void putBoolean(String key, boolean value) { editor.putBoolean(key, value); }
            @Override public void remove(String key) { editor.remove(key); }
            @Override public void setDoublePowerEnabled(boolean enabled) { DoublePower.enable(app, enabled); }
        };
    }

    static void setMasterEnabled(Context c, boolean on) {
        Context app = c.getApplicationContext();
        SharedPreferences.Editor editor = prefs(app).edit();
        BridgeCascade.setMaster(writer(app, editor), on);
        editor.apply();
    }

    static void applyPause(Context app, SharedPreferences.Editor editor) {
        editor.putBoolean("on", false);
        BridgeCascade.clearBridgeSubToggles(writer(app, editor));
    }

    static void setCircleEnabled(Context c, boolean on) {
        Context app = c.getApplicationContext();
        SharedPreferences.Editor editor = prefs(app).edit();
        BridgeCascade.setCircle(writer(app, editor), on);
        editor.apply();
    }

    static void clearStaleVtouch(Context c, long currentVersion) {
        Context app = c.getApplicationContext();
        SharedPreferences p = prefs(app);
        if (p.getBoolean("vtouch", false) && p.getLong("vtVersion", 0) != currentVersion) {
            SharedPreferences.Editor editor = p.edit();
            BridgeCascade.clearVtouchMismatch(writer(app, editor));
            editor.apply();
        }
    }

    static Set<String> readBlocked(SharedPreferences p) {
        return new TreeSet<>(p.getStringSet("blocked", Collections.emptySet()));
    }

    static void writeBlocked(SharedPreferences p, Collection<String> names) {
        p.edit().putStringSet("blocked", new HashSet<>(names)).apply();
    }

    static boolean blockedHasGoogle(SharedPreferences p) {
        return readBlocked(p).contains(AppTrust.GOOGLE);
    }
}
