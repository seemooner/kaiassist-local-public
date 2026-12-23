package io.github.seemooner.kaiassistlocal;

import android.content.*;

final class Diagnostics {
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("local_errors",Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c) { return prefs(c).getBoolean("enabled",false); }

    static synchronized void enable(Context c,boolean on) {
        prefs(c).edit().putBoolean("enabled",on).apply();
    }

    static synchronized void clear(Context c) {
        prefs(c).edit().remove("records").apply();
    }

    static synchronized String update(Context c, ErrorHistory.Kind extra) {
        SharedPreferences p = prefs(c);
        if (extra != null && !enabled(c)) return "";
        String old = p.getString("records","");
        String next = ErrorHistory.update(old,System.currentTimeMillis(),extra);
        if (!old.equals(next)) p.edit().putString("records",next).apply();
        return next;
    }
}
