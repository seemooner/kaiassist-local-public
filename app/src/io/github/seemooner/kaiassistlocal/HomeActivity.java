package io.github.seemooner.kaiassistlocal;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

public final class HomeActivity extends ThemedActivity {
    private static final int PHOTO = 12;
    private static final String[] MODES = {"跟随系统", "浅色", "深色"};
    private SharedPreferences bridgePrefs, flclashPrefs;
    private LinearLayout heroSlot, hintSlot;
    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (p, key) -> runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) refreshState();
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        bridgePrefs = BridgePrefs.prefs(this);
        flclashPrefs = getSharedPreferences("flclash", MODE_PRIVATE);
        BootPolicy.apply(this, bridgePrefs);

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        brandRow.setPadding(dp(2), dp(8), dp(2), dp(14));
        ImageView logo = new ImageView(this);
        logo.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        logoLp.rightMargin = dp(12);
        brandRow.addView(logo, logoLp);
        TextView brand = new TextView(this);
        brand.setText("KaiAssist Local");
        brand.setTextSize(23);
        brand.setTextColor(colors.ink);
        brand.setTypeface(Typeface.create("sans-serif-medium", 0));
        brand.setAccessibilityHeading(true);
        brandRow.addView(brand);
        panel.addView(brandRow);

        heroSlot = new LinearLayout(this);
        heroSlot.setOrientation(LinearLayout.VERTICAL);
        panel.addView(heroSlot);

        hintSlot = new LinearLayout(this);
        hintSlot.setOrientation(LinearLayout.VERTICAL);
        panel.addView(hintSlot);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "核心入口"));
        LinearLayout core = UiWidgets.card(this, tokens);
        core.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.BRIDGE,
                "小V 桥接", "引导配置、悬窗验证与高级选项", null, true,
                () -> open(BridgeSettings.class)));
        core.addView(UiWidgets.divider(this, tokens));
        core.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.CIRCLE,
                "画圈搜索", "磁贴独立于无障碍，含位置预览与示例页", null, true,
                () -> open(CircleSettingsActivity.class)));
        core.addView(UiWidgets.divider(this, tokens));
        core.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.PHOTO,
                "Gemini 修图", "预览确认后交给官方 Gemini（不自动发送）", null, true,
                this::choosePhoto));
        panel.addView(core);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "更多"));
        boolean stacked = UiWidgets.compact(this);
        LinearLayout more = new LinearLayout(this);
        more.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout toolsCard = UiWidgets.card(this, tokens);
        toolsCard.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.TOOLS,
                "工具", "助手直达 · 充电 · 角标 · DNS", null, stacked, this::showTools));
        LinearLayout settingsCard = UiWidgets.card(this, tokens);
        settingsCard.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.SETTINGS,
                "设置", "代理 · 诊断 · 隐私 · 外观", null, stacked, this::showSettings));
        if (stacked) {
            more.addView(toolsCard);
            UiWidgets.addGap(this, more, 10);
            more.addView(settingsCard);
        } else {
            LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            left.rightMargin = dp(5);
            LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            right.leftMargin = dp(5);
            more.addView(toolsCard, left);
            more.addView(settingsCard, right);
        }
        panel.addView(more);

        setContentView(UiWidgets.wrapScroll(this, panel, false));
        refreshState();
    }

    @Override protected void onStart() {
        super.onStart();
        bridgePrefs.registerOnSharedPreferenceChangeListener(prefsListener);
        flclashPrefs.registerOnSharedPreferenceChangeListener(prefsListener);
        BootPolicy.apply(this, bridgePrefs);
        refreshState();
    }

    @Override protected void onStop() {
        bridgePrefs.unregisterOnSharedPreferenceChangeListener(prefsListener);
        flclashPrefs.unregisterOnSharedPreferenceChangeListener(prefsListener);
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        Diagnostics.update(this, null);
        refreshState();
    }

    private void refreshState() {
        if (isFinishing() || isDestroyed()) return;
        boolean on = bridgePrefs.getBoolean("on", false);
        boolean chatgpt = bridgePrefs.getBoolean("chatgpt", false);
        boolean blockedGoogle = BridgePrefs.blockedHasGoogle(bridgePrefs);
        boolean googleSelected = !chatgpt && GoogleSession.selected(this);
        boolean overlaySupported = OverlayPolicy.supported(
                android.os.Build.VERSION.SDK_INT, android.os.Build.MODEL, false);
        OverlayObservation.State obs = BridgeService.overlay.read(android.os.SystemClock.elapsedRealtime());
        Boolean enabledInSettings = !BridgeService.connected ? RecoveryPanel.accessibilityEnabled(this) : null;

        SetupStepper.Snapshot snap = SetupStepper.evaluate(on, BridgeService.connected,
                BridgeService.configuring, BridgeService.configurationFailed,
                enabledInSettings, chatgpt, googleSelected, blockedGoogle, obs, overlaySupported);

        heroSlot.removeAllViews();
        String proxyLine = FlClash.summary(this).replace('\n', ' ');
        heroSlot.addView(UiWidgets.statusCard(this, tokens, snap.tone,
                snap.bridgeLine, snap.overlayLine, proxyLine,
                snap.primaryLabel, () -> runPrimary(snap.primaryAction)));

        hintSlot.removeAllViews();
        if (snap.showFirstRunHint) {
            UiWidgets.addGap(this, hintSlot, 8);
            hintSlot.addView(UiWidgets.infoBox(this, tokens,
                    "首次使用建议先完成小V桥接配置，并保留「自动点击麦克风」关闭以测试 Gemini 原生收音。"));
        }
    }

    private void runPrimary(SetupStepper.PrimaryAction action) {
        switch (action) {
            case RETRY_CONFIG:
                BridgeService.retryConfiguration();
                refreshState();
                break;
            case OPEN_BLOCKED:
                open(BlockedAppsActivity.class);
                break;
            case OPEN_ASSISTANT_SETTINGS:
                UiGuards.openSettings(this,
                        new Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS),
                        "请在系统设置中选择默认数字助理");
                break;
            case OPEN_ACCESSIBILITY:
                UiGuards.openSettings(this,
                        new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS),
                        "请在系统设置中手动授权无障碍");
                break;
            case ENABLE_BRIDGE:
                BridgePrefs.setMasterEnabled(this, true);
                refreshState();
                break;
            case OPEN_CHATGPT:
                assistant(true);
                break;
            case TEST_OVERLAY:
                if (BridgePrefs.blockedHasGoogle(bridgePrefs)) {
                    Toast.makeText(this, "Google 已在排除名单中", Toast.LENGTH_SHORT).show();
                    return;
                }
                VoiceOverlay36.Result res = BridgeService.requestOverlay(this);
                Toast.makeText(this, OverlayResultText.fromRequestName(res.name()), Toast.LENGTH_LONG).show();
                refreshState();
                break;
            default:
                RecoveryPanel.show(this);
                break;
        }
    }

    private void showTools() {
        String[] items = {
            "打开 Gemini",
            "打开 ChatGPT",
            "充电监控与常亮",
            "通知与桌面角标",
            "私人 DNS 与辅助定位"
        };
        new AlertDialog.Builder(this).setTitle("工具").setItems(items, (d, w) -> {
            switch (w) {
                case 0: assistant(false); break;
                case 1: assistant(true); break;
                case 2: open(BatteryPanel.class); break;
                case 3: open(BadgePanel.class); break;
                case 4: open(SystemPanel.class); break;
            }
        }).setNegativeButton("关闭", null).show();
    }

    private void showSettings() {
        int currentMode = (mode < 0 || mode >= MODES.length) ? 0 : mode;
        String[] items = {
            "配置 FlClash 联动",
            "运行诊断与恢复",
            "隐私、权限与错误摘要",
            "外观 · " + MODES[currentMode]
        };
        new AlertDialog.Builder(this).setTitle("设置").setItems(items, (d, w) -> {
            switch (w) {
                case 0: FlClash.show(this, this::refreshState); break;
                case 1: RecoveryPanel.show(this); break;
                case 2: open(PrivacyPanel.class); break;
                case 3: showAppearance(currentMode); break;
            }
        }).setNegativeButton("关闭", null).show();
    }

    private void showAppearance(int currentMode) {
        new AlertDialog.Builder(this).setTitle("应用外观")
                .setSingleChoiceItems(MODES, currentMode, (dialog, index) -> {
                    dialog.dismiss();
                    if (index == currentMode) return;
                    getSharedPreferences("appearance", MODE_PRIVATE).edit().putInt("mode", index).apply();
                    recreate();
                }).setNegativeButton("取消", null).show();
    }

    private void open(Class<?> screen) { startActivity(new Intent(this, screen)); }

    private void assistant(boolean chat) {
        startActivity(new Intent(this, AssistantShortcut.class).setAction(Intent.ACTION_MAIN).putExtra("chat", chat));
    }

    private void choosePhoto() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PHOTO);
        } catch (ActivityNotFoundException | SecurityException e) { failed(); }
    }

    private void failed() {
        Toast.makeText(this, "无法选取图片，请从相册分享一张照片到 KaiAssist Local", Toast.LENGTH_SHORT).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PHOTO || result != RESULT_OK) return;
        try {
            Uri uri = data == null ? null : data.getData();
            if (uri == null || !"content".equals(uri.getScheme()) || data.getClipData() != null
                    || (data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) == 0) {
                failed();
                return;
            }
            new Thread(() -> {
                String type;
                try { type = getContentResolver().getType(uri); }
                catch (RuntimeException denied) { type = null; }
                String mime = type;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!ShareInputPolicy.allow(Intent.ACTION_SEND, "content", uri.getEncodedAuthority(), mime, true, 1)) {
                        failed();
                        return;
                    }
                    try {
                        Intent edit = new Intent(this, ShareActivity.class).setAction(Intent.ACTION_SEND)
                                .setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        edit.setClipData(ClipData.newRawUri("photo", uri));
                        startActivity(edit);
                    } catch (RuntimeException denied) { failed(); }
                });
            }, "selected-photo-type").start();
        } catch (RuntimeException malformed) { failed(); }
    }
}
