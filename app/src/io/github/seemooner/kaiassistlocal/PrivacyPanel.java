package io.github.seemooner.kaiassistlocal;

import android.app.AlertDialog;
import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowManager;
import android.widget.*;
import java.util.Date;

public final class PrivacyPanel extends ThemedActivity {
    private SharedPreferences privacyPrefs, bridgePrefs, badgePrefs;
    private TextView bridgeTri, badgeTri, history;
    private Switch askTileBox, saveErrorBox;
    private boolean bindingUi;

    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (p, key) -> runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) refresh();
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("隐私与权限");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        privacyPrefs = getSharedPreferences("privacy", MODE_PRIVATE);
        bridgePrefs = BridgePrefs.prefs(this);
        badgePrefs = getSharedPreferences("badges", MODE_PRIVATE);

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "三态权限与连接"));
        LinearLayout stateCard = UiWidgets.card(this, tokens);
        bridgeTri = triText();
        stateCard.addView(bridgeTri);
        stateCard.addView(UiWidgets.divider(this, tokens));
        badgeTri = triText();
        stateCard.addView(badgeTri);
        stateCard.addView(UiWidgets.divider(this, tokens));
        TextView dataNote = new TextView(this);
        dataNote.setText("关闭应用内功能不会撤销系统授权。更换默认助手、停用无障碍或撤销通知访问均需在系统设置手动完成。");
        dataNote.setTextSize(12.5f);
        dataNote.setTextColor(colors.muted);
        dataNote.setLineSpacing(dp(2), 1f);
        dataNote.setPadding(dp(14), dp(10), dp(14), dp(12));
        stateCard.addView(dataNote);
        panel.addView(stateCard);

        UiWidgets.addGap(this, panel, UiTokens.GAP);
        LinearLayout sysCard = UiWidgets.card(this, tokens);
        sysCard.addView(UiWidgets.actionRow(this, tokens, null,
                "选择默认数字助理", "手动切换或恢复原助手", null, true,
                () -> openSystem(Settings.ACTION_VOICE_INPUT_SETTINGS, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)));
        sysCard.addView(UiWidgets.divider(this, tokens));
        sysCard.addView(UiWidgets.actionRow(this, tokens, null,
                "管理无障碍服务", "手动授权或撤销 KaiAssist Local", null, true,
                () -> openSystem(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        sysCard.addView(UiWidgets.divider(this, tokens));
        sysCard.addView(UiWidgets.actionRow(this, tokens, null,
                "管理通知使用权", "仅用于可选的本地角标统计", null, true,
                () -> openSystem(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        panel.addView(sysCard);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "屏幕分享"));
        LinearLayout shareCard = UiWidgets.card(this, tokens);
        askTileBox = UiWidgets.switchRow(this, tokens, shareCard,
                "点击画圈搜索磁贴后再次询问",
                "仅影响控制中心磁贴。双击电源始终询问，长按搜索条与智慧识屏开启后可直接触发。",
                true, (v, on) -> {
                    if (bindingUi) return;
                    privacyPrefs.edit().putBoolean("askTile", on).apply();
                });
        shareCard.addView(UiWidgets.divider(this, tokens));
        shareCard.addView(UiWidgets.actionRow(this, tokens, null,
                "管理画圈搜索入口", "分别查看四个入口依赖与风险提示", null, true,
                () -> startActivity(new Intent(this, CircleSettingsActivity.class))));
        shareCard.addView(UiWidgets.divider(this, tokens));
        shareCard.addView(UiWidgets.actionRow(this, tokens, null,
                "管理小V桥接", "调整桥接开关、排除名单与高级设置", null, true,
                () -> startActivity(new Intent(this, BridgeSettings.class))));
        panel.addView(shareCard);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "本地错误摘要"));
        LinearLayout errCard = UiWidgets.card(this, tokens);
        saveErrorBox = UiWidgets.switchRow(this, tokens, errCard,
                "记录助手、画圈搜索和图片读取失败",
                "仅保存时间与固定错误类别，最多 128 条、< 1 MiB，满 7 天自动清理，无导出或上传。",
                true, (v, on) -> {
                    if (bindingUi) return;
                    Diagnostics.enable(this, on);
                });
        errCard.addView(UiWidgets.divider(this, tokens));
        LinearLayout clearWrap = new LinearLayout(this);
        clearWrap.setOrientation(LinearLayout.VERTICAL);
        clearWrap.setPadding(dp(14), dp(10), dp(14), dp(12));
        clearWrap.addView(UiWidgets.secondaryButton(this, tokens, "清空错误摘要",
                () -> UiGuards.protect(new AlertDialog.Builder(this)
                        .setTitle("清空全部本地错误摘要？")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("清空", (d, w) -> {
                            Diagnostics.clear(this);
                            refresh();
                        }).show(), true)));
        UiWidgets.addGap(this, clearWrap, 10);
        history = new TextView(this);
        history.setTextSize(13);
        history.setTextColor(colors.muted);
        history.setLineSpacing(dp(3), 1f);
        clearWrap.addView(history);
        errCard.addView(clearWrap);
        panel.addView(errCard);

        setContentView(UiWidgets.wrapScroll(this, panel, true));
        refresh();
    }

    @Override protected void onStart() {
        super.onStart();
        privacyPrefs.registerOnSharedPreferenceChangeListener(prefsListener);
        bridgePrefs.registerOnSharedPreferenceChangeListener(prefsListener);
        badgePrefs.registerOnSharedPreferenceChangeListener(prefsListener);
        refresh();
    }

    @Override protected void onStop() {
        privacyPrefs.unregisterOnSharedPreferenceChangeListener(prefsListener);
        bridgePrefs.unregisterOnSharedPreferenceChangeListener(prefsListener);
        badgePrefs.unregisterOnSharedPreferenceChangeListener(prefsListener);
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private TextView triText() {
        TextView tv = new TextView(this);
        tv.setTextSize(13.5f);
        tv.setTextColor(colors.ink);
        tv.setLineSpacing(dp(3), 1f);
        tv.setPadding(dp(14), dp(12), dp(14), dp(12));
        return tv;
    }

    private void openSystem(String... actions) {
        for (String action : actions) {
            Intent pinned = new Intent(action).setPackage("com.android.settings");
            if (pinned.resolveActivity(getPackageManager()) != null) {
                UiGuards.openSettings(this, pinned, "请手动打开系统设置");
                return;
            }
        }
        for (String action : actions) {
            Intent generic = new Intent(action);
            if (generic.resolveActivity(getPackageManager()) != null) {
                UiGuards.openSettings(this, generic, "请手动打开系统设置");
                return;
            }
        }
        UiGuards.openSettings(this, new Intent(actions[0]), "请手动打开系统设置");
    }

    private void refresh() {
        if (isFinishing() || isDestroyed()) return;
        bindingUi = true;
        try {
            askTileBox.setChecked(privacyPrefs.getBoolean("askTile", false));
            saveErrorBox.setChecked(Diagnostics.enabled(this));
        } finally {
            bindingUi = false;
        }

        boolean bridgeOn = bridgePrefs.getBoolean("on", false);
        Boolean accPerm = BridgeService.connected ? Boolean.TRUE : RecoveryPanel.accessibilityEnabled(this);
        String accPermLabel = accPerm == null ? "未知" : (accPerm ? "已授权" : "未授权");
        bridgeTri.setText("小V桥接（无障碍）\n功能开关：" + (bridgeOn ? "已开启" : "已关闭")
                + " · 系统授权：" + accPermLabel
                + " · 实际连接：" + (BridgeService.connected ? "已连接" : "未连接"));

        boolean badgeOn = badgePrefs.getBoolean("enabled", false);
        Boolean nlPerm = BadgeListener.isConnected() ? Boolean.TRUE : RecoveryPanel.notificationListenerEnabled(this);
        String nlPermLabel = nlPerm == null ? "未知" : (nlPerm ? "已授权" : "未授权");
        badgeTri.setText("通知角标\n功能开关：" + (badgeOn ? "已开启" : "已关闭")
                + " · 系统授权：" + nlPermLabel
                + " · 实际连接：" + (BadgeListener.isConnected() ? "已连接" : "未连接"));

        String[] records = Diagnostics.update(this, null).split("\n");
        StringBuilder text = new StringBuilder();
        for (int i = records.length - 1; i >= 0; i--) {
            if (records[i].isEmpty()) continue;
            String[] parts = records[i].split(":");
            if (parts.length != 2) continue;
            try {
                Date date = new Date(Long.parseLong(parts[0]));
                text.append(android.text.format.DateFormat.format("MM-dd HH:mm", date))
                        .append("  ").append(ErrorHistory.Kind.valueOf(parts[1]).label).append('\n');
            } catch (RuntimeException ignored) { }
        }
        history.setText(text.length() == 0 ? "暂无错误摘要" : text.toString().trim());
    }
}
