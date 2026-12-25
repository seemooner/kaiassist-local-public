package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.*;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;

final class RecoveryPanel {
    static Boolean accessibilityEnabled(Context a) {
        try {
            String list = Settings.Secure.getString(a.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (list == null) return null;
            ComponentName self = new ComponentName(a, BridgeService.class);
            for (String item : list.split(":"))
                if (self.equals(ComponentName.unflattenFromString(item))) return true;
            return false;
        } catch (RuntimeException unavailable) { return null; }
    }

    static Boolean notificationListenerEnabled(Context a) {
        try {
            String list = Settings.Secure.getString(a.getContentResolver(), "enabled_notification_listeners");
            if (list == null) return null;
            ComponentName self = new ComponentName(a, BadgeListener.class);
            for (String item : list.split(":"))
                if (self.equals(ComponentName.unflattenFromString(item))) return true;
            return false;
        } catch (RuntimeException unavailable) { return null; }
    }

    private static String link(Activity a, boolean on) {
        if (on && BridgeService.configurationFailed) return "桥接配置失败，请到桥接页重试";
        if (on && BridgeService.configuring) return "无障碍正在恢复配置，请稍后刷新";
        boolean connected = BridgeService.connected;
        switch (RecoveryPolicy.link(on, connected, on && !connected ? accessibilityEnabled(a) : null)) {
            case OFF: return "小V桥接已关闭";
            case CONNECTED: return "小V桥接已连接";
            case DISABLED: return "无障碍未启用，请检查系统设置";
            case WAITING: return "无障碍已启用，等待系统连接";
            default: return "无障碍未连接，授权状态未知";
        }
    }

    static String summary(Activity a) {
        SharedPreferences p = a.getSharedPreferences("bridge", 0);
        String label = link(a, p.getBoolean("on", false));
        if (p.getBoolean("chatgpt", false)) return label + " · ChatGPT";
        if (!GoogleSession.selected(a)) return label + " · 未确认 Google 助手配置";
        return label + " · Google 已配置\n" + observation();
    }

    static String observation() {
        return OverlayResultText.fromObservation(BridgeService.overlay.read(SystemClock.elapsedRealtime()));
    }

    static String battery(Activity a) {
        try {
            boolean restricted = a.getSystemService(ActivityManager.class).isBackgroundRestricted();
            boolean exempt = a.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(a.getPackageName());
            return (restricted ? "Android 已限制后台运行" : "Android 未报告后台限制")
                    + (exempt ? " · 已豁免电池优化" : " · 未豁免电池优化");
        } catch (RuntimeException unavailable) { return "后台限制状态未知"; }
    }

    static void show(Activity a) {
        a.startActivity(new Intent(a, RecoveryActivity.class));
    }
}
