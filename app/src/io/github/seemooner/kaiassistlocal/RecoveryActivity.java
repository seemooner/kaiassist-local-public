package io.github.seemooner.kaiassistlocal;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;

/** Full-screen structured diagnostics screen replacing the legacy RecoveryPanel AlertDialog. */
public final class RecoveryActivity extends ThemedActivity {
    private LinearLayout bodySlot;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        panel.addView(UiWidgets.pageHeader(this, tokens, "运行诊断与恢复", null, false, false));

        bodySlot = new LinearLayout(this);
        bodySlot.setOrientation(LinearLayout.VERTICAL);
        panel.addView(bodySlot);

        UiWidgets.addGap(this, panel, 14);
        panel.addView(UiWidgets.secondaryButton(this, tokens, "刷新诊断", this::refresh));

        setContentView(UiWidgets.wrapScroll(this, panel, true));
        refresh();
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        if (bodySlot == null || isFinishing() || isDestroyed()) return;
        bodySlot.removeAllViews();

        SharedPreferences p = BridgePrefs.prefs(this);
        boolean masterOn = p.getBoolean("on", false);
        boolean chatgpt = p.getBoolean("chatgpt", false);
        boolean googleSelected = !chatgpt && GoogleSession.selected(this);
        boolean googleOk = AppTrust.trusted(this, AppTrust.GOOGLE);
        boolean geminiOk = AppTrust.trusted(this, AppTrust.GEMINI);
        boolean chatOk = AppTrust.trusted(this, "com.openai.chatgpt");
        OverlayObservation.State obs = BridgeService.overlay.read(SystemClock.elapsedRealtime());
        boolean resetSuggested = !chatgpt && googleSelected && OverlayResultText.needsAssistantReset(obs);

        if (resetSuggested) {
            bodySlot.addView(UiWidgets.riskBanner(this, tokens,
                    "悬窗未响应排查：Google 或 Gemini 更新后，系统语音服务偶发卡死。可点击下方「Google 已配置但没有悬窗」，手动将默认数字助理切换一次「Google → 无 → Google」后返回复测。"));
            UiWidgets.addGap(this, bodySlot, 8);
        }

        bodySlot.addView(UiWidgets.sectionTitle(this, tokens, "已观察到的事实"));
        LinearLayout facts = UiWidgets.card(this, tokens);
        facts.addView(UiWidgets.kvRow(this, tokens, "小V桥接", null,
                masterOn ? "已开启" : "已关闭", masterOn && BridgeService.connected, false));
        facts.addView(UiWidgets.divider(this, tokens));
        facts.addView(UiWidgets.kvRow(this, tokens, "无障碍连接", null,
                BridgeService.connected ? "已连接" : "未连接", BridgeService.connected, masterOn && !BridgeService.connected));
        facts.addView(UiWidgets.divider(this, tokens));
        facts.addView(UiWidgets.kvRow(this, tokens, "悬窗观察",
                OverlayResultText.fromObservation(obs), null, false, false));
        facts.addView(UiWidgets.divider(this, tokens));
        facts.addView(UiWidgets.kvRow(this, tokens, "Google 应用", null,
                googleOk ? "签名已核验" : "未核验", googleOk, !googleOk));
        facts.addView(UiWidgets.divider(this, tokens));
        facts.addView(UiWidgets.kvRow(this, tokens, "Gemini 应用", null,
                geminiOk ? "签名已核验" : "未核验", geminiOk, !geminiOk));
        facts.addView(UiWidgets.divider(this, tokens));
        facts.addView(UiWidgets.kvRow(this, tokens, "后台与电池", batteryState(), null, false, false));
        facts.addView(UiWidgets.divider(this, tokens));
        facts.addView(UiWidgets.kvRow(this, tokens, "前台通知", null,
                BridgeMonitor.running ? "运行中" : "未运行", BridgeMonitor.running, false));
        facts.addView(UiWidgets.divider(this, tokens));
        facts.addView(UiWidgets.kvRow(this, tokens, "重启策略",
                p.getBoolean("resume", false) ? "沿用上次开关" : "默认暂停", null, false, false));
        bodySlot.addView(facts);

        bodySlot.addView(UiWidgets.sectionTitle(this, tokens, "兼容状态"));
        LinearLayout compat = UiWidgets.card(this, tokens);
        compat.addView(UiWidgets.kvRow(this, tokens, "设备与接口",
                CompatibilityInfo.deviceLine(Build.VERSION.SDK_INT, Build.MODEL), null, false, false));
        compat.addView(UiWidgets.divider(this, tokens));
        compat.addView(UiWidgets.kvRow(this, tokens, "助手状态",
                CompatibilityInfo.assistantLine(chatgpt, googleSelected, googleOk, geminiOk, chatOk), null, false, false));
        compat.addView(UiWidgets.divider(this, tokens));
        compat.addView(UiWidgets.kvRow(this, tokens, "代理联动",
                CompatibilityInfo.proxyLine(FlClash.compatState(this)), null, false, false));
        bodySlot.addView(compat);

        bodySlot.addView(UiWidgets.sectionTitle(this, tokens, "未知项（本应用无法推断）"));
        bodySlot.addView(UiWidgets.infoBox(this, tokens,
                "• Google / Gemini 内部语音服务实时健康状态\n• Gemini 是否已成功联网并完成问答\n• OriginOS 自启动、后台弹出界面与任务锁定设置"));

        bodySlot.addView(UiWidgets.sectionTitle(this, tokens, "可选手动操作"));
        LinearLayout actions = UiWidgets.card(this, tokens);
        View accRow = UiWidgets.actionRow(this, tokens, UiIcons.Kind.SHIELD,
                "检查无障碍连接", "前往系统无障碍设置核对授权", null, true,
                () -> explain("检查无障碍连接",
                        "在已下载的服务中检查 KaiAssist Local。无障碍可查看限定窗口内容，仅在信任时授权。系统重连后返回复查。",
                        new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        View resetRow = UiWidgets.actionRow(this, tokens, UiIcons.Kind.PULSE,
                "Google 已配置但没有悬窗", "查看手动重置默认数字助理步骤", null, true,
                () -> explain("Google 已配置但没有悬窗",
                        "先在桥接页单独测试悬窗。若更新后无响应，记下原助手并确认可恢复后，手动将默认数字助理临时设为无，再选回 Google。切换会中断助手，请复核相关设置后回到桥接页复测。",
                        new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)));
        if (resetSuggested) {
            actions.addView(resetRow);
            actions.addView(UiWidgets.divider(this, tokens));
            actions.addView(accRow);
        } else {
            actions.addView(accRow);
            actions.addView(UiWidgets.divider(this, tokens));
            actions.addView(resetRow);
        }
        actions.addView(UiWidgets.divider(this, tokens));
        actions.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.SETTINGS,
                "OriginOS 后台与自启动", "前往应用详情检查系统后台策略", null, true,
                () -> explain("OriginOS 后台与自启动",
                        "清理未锁定任务卡片可能触发系统强停并关闭无障碍，需手动重新授权。可按需锁定卡片，或在系统设置核对自启动、后台耗电管理与后台弹出界面。放宽限制可能增加耗电。",
                        new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))));
        actions.addView(UiWidgets.divider(this, tokens));
        actions.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.BRIDGE,
                "重启恢复与前台通知", "前往桥接设置调整重启策略或启动通知", null, true,
                () -> explain("重启恢复与前台通知",
                        "默认重启后暂停。进程冷启动时若无法核实重启计数且未选择沿用，也会暂停。开启沿用不会重新授予无障碍。前台通知需手动启动，不保证进程常驻。",
                        new Intent(this, BridgeSettings.class))));
        bodySlot.addView(actions);
    }

    private String batteryState() {
        try {
            boolean restricted = getSystemService(ActivityManager.class).isBackgroundRestricted();
            boolean exempt = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
            return (restricted ? "已限制后台" : "未限制后台") + " · " + (exempt ? "已豁免优化" : "未豁免优化");
        } catch (RuntimeException unavailable) {
            return "状态未知";
        }
    }

    private void explain(String title, String text, Intent intent) {
        UiGuards.protect(new AlertDialog.Builder(this).setTitle(title).setMessage(text)
                .setNegativeButton("取消", null).setPositiveButton("打开设置", (d, w) ->
                        UiGuards.openSettings(this, intent, "入口不可用，请在系统设置中手动查找")).show(), true);
    }
}
