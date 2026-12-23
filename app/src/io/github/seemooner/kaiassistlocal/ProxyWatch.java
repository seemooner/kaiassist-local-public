package io.github.seemooner.kaiassistlocal;

import android.content.Context;
import android.net.*;
import android.os.*;

/** Two passive, bounded observations. No connectivity probes or retry actions. */
final class ProxyWatch {
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static Object pending;

    static void cancel() {
        if (pending != null) main.removeCallbacksAndMessages(pending);
        pending = null;
    }

    static void begin(Context context,long issued) {
        cancel();
        Context app = context.getApplicationContext();
        Object token = new Object();
        pending = token;
        long base = SystemClock.uptimeMillis();
        main.postAtTime(() -> sample(app,token,issued,false),token,base+2000);
        main.postAtTime(() -> sample(app,token,issued,true),token,base+7000);
    }

    private static void sample(Context app,Object token,long issued,boolean last) {
        if (pending != token) return;
        if (!ProxyNetworks.observationDue(issued,SystemClock.elapsedRealtime())) { cancel(); return; }
        try {
            if (!BridgeService.connected || !app.getSharedPreferences("bridge",0).getBoolean("on",false)
                    || !FlClash.trusted(app)) {
                FlClash.reset();
                return;
            }
            boolean visible = visible(app);
            long now = SystemClock.elapsedRealtime();
            if (!ProxyNetworks.observationDue(issued,now)) { cancel(); return; }
            if (visible || last) {
                cancel();
                FlClash.finishObservation(issued,now,visible);
            }
        } catch (RuntimeException unavailable) {
            cancel();
            FlClash.finishObservation(issued,SystemClock.elapsedRealtime(),false);
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean visible(Context app) {
        ConnectivityManager cm = app.getSystemService(ConnectivityManager.class);
        if (cm == null) return false;
        for (Network network : cm.getAllNetworks()) {
            NetworkCapabilities caps = cm.getNetworkCapabilities(network);
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return true;
        }
        return false;
    }
}
