package io.github.seemooner.kaiassistlocal;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

/** Called on system rebind or settings launch. Never writes system settings. */
final class BootPolicy {
    private static boolean first = true;
    static void apply(Context c, SharedPreferences prefs) {
        int current;
        try {
            current = Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);
        } catch (RuntimeException unavailable) { current = -1; }
        int previous = prefs.getInt("lastBoot",-1);
        boolean resume = prefs.getBoolean("resume",false);
        boolean pause = RecoveryPolicy.unverified(first,previous,current,resume,prefs.getBoolean("on",false));
        first = false;
        RecoveryPolicy.Boot action = RecoveryPolicy.boot(previous,current,resume);
        if (!pause && action == RecoveryPolicy.Boot.NONE) return;
        SharedPreferences.Editor update = prefs.edit();
        if (current >= 0) update.putInt("lastBoot",current);
        if (pause || action == RecoveryPolicy.Boot.PAUSE) {
            update.putBoolean("on",false).putBoolean("mic",false).putBoolean("vtouch",false).putBoolean("pill",false);
        }
        update.apply();
    }
}
