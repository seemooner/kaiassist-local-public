package io.github.seemooner.kaiassistlocal;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.Toast;

final class RecoveryPanel {
    private static Boolean enabled(Activity a) {
        try {
            String list = Settings.Secure.getString(a.getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (list == null) return null;
            ComponentName self = new ComponentName(a,BridgeService.class);
            for (String item : list.split(":"))
                if (self.equals(ComponentName.unflattenFromString(item))) return true;
            return false;
        } catch (RuntimeException unavailable) { return null; }
    }

    private static String link(Activity a,boolean on) {
        if (on && BridgeService.configurationFailed) return "桥接配置失败，请到桥接页重试";
        if (on && BridgeService.configuring) return "无障碍正在恢复配置，请稍后刷新";
        boolean connected = BridgeService.connected;
        switch (RecoveryPolicy.link(on,connected,on && !connected ? enabled(a) : null)) {
            case OFF: return "小V桥接已关闭";
            case CONNECTED: return "小V桥接已连接";
            case DISABLED: return "无障碍未启用，请检查系统设置";
            case WAITING: return "无障碍已启用，等待系统连接";
            default: return "无障碍未连接，授权状态未知";
        }
    }

    static String summary(Activity a) {
        SharedPreferences p = a.getSharedPreferences("bridge",0);
        String label = link(a,p.getBoolean("on",false));
        if (p.getBoolean("chatgpt",false)) return label+" · ChatGPT";
        if (!GoogleSession.selected(a)) return label+" · 未确认 Google 助手配置";
        return label+" · Google 已配置\n"+observation();
    }

    private static String observation() {
        switch (BridgeService.overlay.read(SystemClock.elapsedRealtime())) {
            case REJECTED: return "上次悬窗请求未获接受，请检查助手设置";
            case PENDING: return "已请求悬窗，5 秒后可刷新诊断";
            case UNCONFIRMED: return "上次未检测到悬窗，请手动验证";
            case OBSERVED: return "最近观察到 Gemini 悬窗事件";
            default: return "悬窗状态待验证";
        }
    }

    static String battery(Activity a) {
        try {
            boolean restricted = a.getSystemService(ActivityManager.class).isBackgroundRestricted();
            boolean exempt = a.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(a.getPackageName());
            return (restricted ? "Android 已限制后台运行" : "Android 未报告后台限制")
                    +(exempt ? " · 已豁免电池优化" : " · 未豁免电池优化");
        } catch (RuntimeException unavailable) { return "后台限制状态未知"; }
    }

    private static String snapshot(Activity a) {
        SharedPreferences p = a.getSharedPreferences("bridge",0);
        return summary(a)+"\n无障碍服务 · "+(BridgeService.connected ? "已连接" : "未连接")
                +"\nGoogle 应用 · "+identity(a,AppTrust.GOOGLE)+"\nGemini 应用 · "+identity(a,AppTrust.GEMINI)
                +"\n"+battery(a)+"\n前台通知 · "+(BridgeMonitor.running ? "运行中" : "未运行")
                +"\n重启后 · "+(p.getBoolean("resume",false) ? "沿用上次开关" : "暂停桥接和自动操作")
                +"\n\n以上为本次检查结果。Google 内部服务及 OriginOS 自启动状态需手动核实。";
    }

    private static String identity(Activity a,String pkg) {
        return AppTrust.trusted(a,pkg) ? "签名已核验" : "未安装、已停用或签名未通过";
    }

    static void show(Activity a) {
        new AlertDialog.Builder(a).setTitle("运行诊断").setMessage(snapshot(a))
                .setNegativeButton("关闭",null)
                .setNeutralButton("刷新",(d,w) -> show(a))
                .setPositiveButton("恢复指南",(d,w) -> guide(a)).show();
    }

    private static void guide(Activity a) {
        String[] choices = {"检查无障碍连接","Google 已配置但没有悬窗","OriginOS 后台与自启动","重启恢复与前台通知"};
        new AlertDialog.Builder(a).setTitle("选择要检查的项目").setItems(choices,(d,w) -> {
            switch (w) {
                case 0:
                    explain(a,choices[w],"在已下载的服务中检查 KaiAssist Local。无障碍可查看屏幕并操作界面，仅在信任时授权。系统重连后返回首页复查。",new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    break;
                case 1:
                    explain(a,choices[w],"先在桥接页单独测试悬窗。若多次无响应，记下原助手，确认可以恢复后，手动将默认数字助理临时设为无，再选回 Google。切换会中断助手，可能影响屏幕共享设置，请复核。回到桥接页复测。",new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS));
                    break;
                case 2:
                    explain(a,choices[w],"OriginOS 清理未锁定卡片可能触发系统强停并关闭无障碍，需手动重新授权。可按需锁定最近任务卡片，或在系统设置检查自启动、后台耗电管理与后台弹出界面。放宽后台限制可能增加耗电。",new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.getPackageName())));
                    break;
                case 3:
                    explain(a,choices[w],"默认重启后暂停。进程冷启动时若无法核实重启计数且未选择沿用，也会暂停。开启沿用开关会保留先前启用的自动收音和识屏等设置，不会重新授权无障碍。前台通知需单独启动，不保证进程常驻。",new Intent(a,BridgeSettings.class));
                    break;
            }
        }).setNegativeButton("取消",null).show();
    }

    private static void explain(Activity a,String title,String text,Intent intent) {
        UiGuards.protect(new AlertDialog.Builder(a).setTitle(title).setMessage(text)
                .setNegativeButton("取消",null).setPositiveButton("打开设置",(d,w) ->
                        UiGuards.openSettings(a,intent,"入口不可用，请在系统设置中手动查找")).show(),true);
    }
}
