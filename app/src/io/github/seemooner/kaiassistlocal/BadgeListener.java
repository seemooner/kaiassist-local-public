package io.github.seemooner.kaiassistlocal;

import android.app.Notification;
import android.content.*;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

public final class BadgeListener extends NotificationListenerService
        implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final Map<String,Integer> counts = new HashMap<>();
    private static final Set<String> sent = new HashSet<>();
    private static BadgeListener current;
    private static boolean connected, fresh;
    static boolean isConnected() { return connected; }
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences settings;
    private boolean queued;

    static String summary(Set<String> packages) {
        if (!connected) return "等待系统通知访问连接";
        if (!fresh) return "等待同步";
        StringBuilder text = new StringBuilder("活动通知条数");
        for (String pkg : new TreeSet<>(packages)) {
            text.append("\n").append(pkg).append(" · ").append(counts.getOrDefault(pkg,0));
            if (!sent.contains(pkg)) text.append("（仅本页）");
        }
        return text.toString();
    }

    @Override public void onListenerConnected() {
        if (settings != null) settings.unregisterOnSharedPreferenceChangeListener(this);
        settings = getSharedPreferences("badges",MODE_PRIVATE);
        settings.registerOnSharedPreferenceChangeListener(this);
        BadgeListener previous = current;
        current = this;
        connected = true;
        if (previous != null && previous != this) previous.disconnect();
        sync();
    }
    private void reset() {
        handler.removeCallbacksAndMessages(null);
        queued = false;
        for (String pkg : sent) VivoBadge.publish(this,pkg,0);
        counts.clear();
        sent.clear();
        fresh = false;
    }
    private void disconnect() {
        handler.removeCallbacksAndMessages(null);
        queued = false;
        if (settings != null) {
            settings.unregisterOnSharedPreferenceChangeListener(this);
            settings = null;
        }
        if (current == this) {
            current = null;
            connected = false;
            reset();
        }
    }
    @Override public void onDestroy() { disconnect(); super.onDestroy(); }
    @Override public void onListenerDisconnected() { disconnect(); }
    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key) {
        if (current != this || settings == null) return;
        reset();
        sync();
    }

    private void changed(StatusBarNotification sbn) {
        if (current != this || settings == null || queued || sbn == null || !settings.getBoolean("enabled",false)
                || !android.os.Process.myUserHandle().equals(sbn.getUser())
                || !settings.getStringSet("packages",Collections.emptySet()).contains(sbn.getPackageName())) return;
        queued = true;
        handler.postDelayed(this::sync,200);
    }
    @Override public void onNotificationPosted(StatusBarNotification sbn) { changed(sbn); }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) { changed(sbn); }

    private void sync() {
        queued = false;
        if (current != this || settings == null || !settings.getBoolean("enabled",false)) return;
        Set<String> packages = settings.getStringSet("packages",Collections.emptySet());
        if (packages.isEmpty()) return;
        try {
            StatusBarNotification[] active = getActiveNotifications();
            if (active == null) { reset(); return; }
            BadgeCounter counter = new BadgeCounter();
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] salt = new byte[32];
            new SecureRandom().nextBytes(salt);
            for (StatusBarNotification item : active) {
                if (item == null || !android.os.Process.myUserHandle().equals(item.getUser())
                        || !packages.contains(item.getPackageName())) continue;
                Notification n = item.getNotification();
                if (n == null || !BadgeRules.eligible(packages,item.getPackageName(),true,item.isOngoing(),
                        (n.flags & Notification.FLAG_GROUP_SUMMARY)!=0,n.visibility==Notification.VISIBILITY_SECRET)) continue;
                // Notification keys may contain private tags. Only transient digests enter the counter.
                sha.update(salt);
                String token = Base64.getEncoder().encodeToString(sha.digest(item.getKey().getBytes(StandardCharsets.UTF_8)));
                counter.update(token,item.getPackageName(),true);
            }
            for (String pkg : packages) {
                int value = counter.count(pkg);
                if (counts.getOrDefault(pkg,-1) == value) continue;
                counts.put(pkg,value);
                if (VivoBadge.publish(this,pkg,value)) sent.add(pkg);
                else sent.remove(pkg);
            }
            fresh = true;
        } catch (RuntimeException | NoSuchAlgorithmException unavailable) { reset(); }
    }
}
