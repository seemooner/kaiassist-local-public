package io.github.seemooner.kaiassistlocal;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.*;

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

    private static String identity(Activity a, String pkg) {
        return AppTrust.trusted(a, pkg) ? "签名已核验" : "未安装、已停用或签名未通过";
    }

    private static UiTokens tokensFor(Activity a) {
        if (a instanceof ThemedActivity) return ((ThemedActivity) a).tokens;
        int mode = a.getSharedPreferences("appearance", Context.MODE_PRIVATE).getInt("mode", 0);
        boolean night = (a.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        return new UiTokens(new Palette(mode, night));
    }

    static void show(Activity a) {
        SharedPreferences p = BridgePrefs.prefs(a);
        boolean chatgpt = p.getBoolean("chatgpt", false);
        boolean googleSelected = !chatgpt && GoogleSession.selected(a);
        boolean googleOk = AppTrust.trusted(a, AppTrust.GOOGLE);
        boolean geminiOk = AppTrust.trusted(a, AppTrust.GEMINI);
        boolean chatOk = AppTrust.trusted(a, "com.openai.chatgpt");
        UiTokens t = tokensFor(a);

        OverlayObservation.State obs = BridgeService.overlay.read(SystemClock.elapsedRealtime());
        boolean resetSuggested = !chatgpt && googleSelected && OverlayResultText.needsAssistantReset(obs);

        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = UiWidgets.dp(a, 14);
        content.setPadding(pad, UiWidgets.dp(a, 8), pad, pad);

        if (resetSuggested) {
            content.addView(UiWidgets.riskBanner(a, t,
                    "悬窗未响应排查：Google 或 Gemini 更新后，系统语音服务偶发卡死。可点击下方「Google 已配置但没有悬窗」，手动将默认数字助理切换一次「Google → 无 → Google」后返回复测。"));
            UiWidgets.addGap(a, content, 8);
        }

        content.addView(UiWidgets.sectionTitle(a, t, "已观察到的事实"));
        LinearLayout facts = UiWidgets.card(a, t);
        String factsText = summary(a)
                + "\n无障碍服务：" + (BridgeService.connected ? "已连接" : "未连接")
                + "\nGoogle 应用：" + identity(a, AppTrust.GOOGLE)
                + "\nGemini 应用：" + identity(a, AppTrust.GEMINI)
                + "\n" + battery(a)
                + "\n前台通知：" + (BridgeMonitor.running ? "运行中" : "未运行")
                + "\n重启策略：" + (p.getBoolean("resume", false) ? "沿用上次开关" : "默认暂停桥接与自动操作");
        TextView ftv = new TextView(a);
        ftv.setText(factsText);
        ftv.setTextSize(13.5f);
        ftv.setTextColor(t.base.ink);
        ftv.setLineSpacing(UiWidgets.dp(a, 3), 1f);
        ftv.setPadding(pad, pad, pad, pad);
        facts.addView(ftv);
        content.addView(facts);

        content.addView(UiWidgets.sectionTitle(a, t, "兼容状态"));
        LinearLayout compat = UiWidgets.card(a, t);
        TextView ctv = new TextView(a);
        ctv.setText(CompatibilityInfo.deviceLine(Build.VERSION.SDK_INT, Build.MODEL)
                + "\n" + CompatibilityInfo.assistantLine(chatgpt, googleSelected, googleOk, geminiOk, chatOk)
                + "\n" + CompatibilityInfo.proxyLine(FlClash.compatState(a)));
        ctv.setTextSize(13f);
        ctv.setTextColor(t.base.muted);
        ctv.setLineSpacing(UiWidgets.dp(a, 3), 1f);
        ctv.setPadding(pad, pad, pad, pad);
        compat.addView(ctv);
        content.addView(compat);

        content.addView(UiWidgets.sectionTitle(a, t, "未知项（本应用无法推断）"));
        content.addView(UiWidgets.infoBox(a, t,
                "• Google / Gemini 内部语音服务实时健康状态\n• Gemini 是否已成功联网并完成问答\n• OriginOS 自启动、后台弹出界面与任务锁定设置"));

        content.addView(UiWidgets.sectionTitle(a, t, "可选手动操作"));
        LinearLayout actions = UiWidgets.card(a, t);
        AlertDialog[] holder = new AlertDialog[1];
        android.view.View accRow = UiWidgets.actionRow(a, t, null,
                "检查无障碍连接", "前往系统无障碍设置核对授权", null, true, () -> {
                    if (holder[0] != null) holder[0].dismiss();
                    explain(a, "检查无障碍连接",
                            "在已下载的服务中检查 KaiAssist Local。无障碍可查看限定窗口内容，仅在信任时授权。系统重连后返回首页复查。",
                            new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                });
        android.view.View resetRow = UiWidgets.actionRow(a, t, null,
                "Google 已配置但没有悬窗", "查看手动重置默认数字助理步骤", null, true, () -> {
                    if (holder[0] != null) holder[0].dismiss();
                    explain(a, "Google 已配置但没有悬窗",
                            "先在桥接页单独测试悬窗。若更新后无响应，记下原助手并确认可恢复后，手动将默认数字助理临时设为无，再选回 Google。切换会中断助手，请复核相关设置后回到桥接页复测。",
                            new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS));
                });
        if (resetSuggested) {
            actions.addView(resetRow);
            actions.addView(UiWidgets.divider(a, t));
            actions.addView(accRow);
        } else {
            actions.addView(accRow);
            actions.addView(UiWidgets.divider(a, t));
            actions.addView(resetRow);
        }
        actions.addView(UiWidgets.divider(a, t));
        actions.addView(UiWidgets.actionRow(a, t, null,
                "OriginOS 后台与自启动", "前往应用详情检查系统后台策略", null, true, () -> {
                    if (holder[0] != null) holder[0].dismiss();
                    explain(a, "OriginOS 后台与自启动",
                            "清理未锁定任务卡片可能触发系统强停并关闭无障碍，需手动重新授权。可按需锁定卡片，或在系统设置核对自启动、后台耗电管理与后台弹出界面。放宽限制可能增加耗电。",
                            new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName())));
                }));
        actions.addView(UiWidgets.divider(a, t));
        actions.addView(UiWidgets.actionRow(a, t, null,
                "重启恢复与前台通知", "前往桥接设置调整重启策略或启动通知", null, true, () -> {
                    if (holder[0] != null) holder[0].dismiss();
                    explain(a, "重启恢复与前台通知",
                            "默认重启后暂停。进程冷启动时若无法核实重启计数且未选择沿用，也会暂停。开启沿用不会重新授予无障碍。前台通知需手动启动，不保证进程常驻。",
                            new Intent(a, BridgeSettings.class));
                }));
        content.addView(actions);

        ScrollView scroll = new ScrollView(a);
        scroll.setFilterTouchesWhenObscured(true);
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(a)
                .setTitle("运行诊断与恢复")
                .setView(scroll)
                .setNegativeButton("关闭", null)
                .setNeutralButton("刷新", (d, w) -> show(a))
                .show();
        holder[0] = dialog;
        UiGuards.protect(dialog, true);
    }

    private static void explain(Activity a, String title, String text, Intent intent) {
        UiGuards.protect(new AlertDialog.Builder(a).setTitle(title).setMessage(text)
                .setNegativeButton("取消", null).setPositiveButton("打开设置", (d, w) ->
                        UiGuards.openSettings(a, intent, "入口不可用，请在系统设置中手动查找")).show(), true);
    }
}
