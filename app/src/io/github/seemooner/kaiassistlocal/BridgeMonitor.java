package io.github.seemooner.kaiassistlocal;

import android.app.*;
import android.content.*;
import android.os.IBinder;

/** Foreground indicator for a user-started session. No polling or restart loop. */
public final class BridgeMonitor extends Service implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String CHANNEL = "bridge_session";
    private SharedPreferences prefs;
    static volatile boolean running;

    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("bridge",MODE_PRIVATE);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL,"桥接运行状态",NotificationManager.IMPORTANCE_LOW));
        prefs.registerOnSharedPreferenceChangeListener(this);
    }

    @Override public int onStartCommand(Intent intent,int flags,int id) {
        if (intent == null || "stop".equals(intent.getAction())) {
            if (intent != null) {
                prefs.edit().putBoolean("on",false).putBoolean("mic",false)
                        .putBoolean("vtouch",false).putBoolean("pill",false).apply();
            }
            running = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        if ((!BridgeService.connected && !BridgeService.configuring) || !prefs.getBoolean("on",false)
                || !getSystemService(NotificationManager.class).areNotificationsEnabled()) {
            running = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        PendingIntent stop = PendingIntent.getService(this,1,new Intent(this,BridgeMonitor.class)
                .setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_manage)
                .setContentTitle("KaiAssist Local · 桥接运行中").setOngoing(true)
                .setContentText("关闭桥接或断开无障碍连接时结束")
                .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,BridgeSettings.class),PendingIntent.FLAG_IMMUTABLE))
                .addAction(new Notification.Action.Builder(null,"暂停桥接",stop).build()).build();
        try {
            if (android.os.Build.VERSION.SDK_INT >= 34)
                startForeground(81,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(81,n);
        } catch (RuntimeException unavailable) {
            running = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        running = true;
        onSharedPreferenceChanged(prefs,"on");
        return START_NOT_STICKY;
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key) {
        if (!p.getBoolean("on",false) || (!BridgeService.connected && !BridgeService.configuring)) { running = false; stopSelf(); }
    }
    @Override public void onDestroy() {
        running = false;
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
