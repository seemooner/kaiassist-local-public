package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

public final class BridgeSettings extends ThemedActivity {
    private SharedPreferences state;
    private AccessPanel access;
    private LinearLayout heroSlot, guideBody, advBody, blockedSlot;
    private TextView guideToggle, advToggle, monitorStatus;
    private Switch masterBox, chatBox, micBox, dismissBox, backBox, resumeBox;
    private boolean bindingUi, advExpanded;
    private Boolean guideOverride;
    private String lastRequestFeedback;

    private final Runnable refreshStatus = () -> {
        if (isDestroyed() || isFinishing()) return;
        reconcileUi();
    };

    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (p, key) -> runOnUiThread(() -> {
                if (!isDestroyed() && !isFinishing()) reconcileUi();
            });

    private void refreshSoon() {
        if (heroSlot == null) return;
        heroSlot.removeCallbacks(refreshStatus);
        heroSlot.postDelayed(refreshStatus, 1600);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (saved == null && getIntent().getBooleanExtra("circleSettings", false)) {
            startActivity(new Intent(this, CircleSettingsActivity.class));
            finish();
            return;
        }
        if (saved != null) {
            advExpanded = saved.getBoolean("advExpanded", false);
            if (saved.containsKey("guideOverride")) guideOverride = saved.getBoolean("guideOverride");
        }
        setTitle("小V 桥接与首次配置");
        state = BridgePrefs.prefs(this);
        BootPolicy.apply(this, state);
        BridgePrefs.clearStaleVtouch(this, BridgeService.version(this));

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        panel.addView(UiWidgets.pageHeader(this, tokens, "小V 桥接与首次配置", null, false, false));

        heroSlot = new LinearLayout(this);
        heroSlot.setOrientation(LinearLayout.VERTICAL);
        panel.addView(heroSlot);

        UiWidgets.addGap(this, panel, UiTokens.GAP);
        LinearLayout quick = UiWidgets.card(this, tokens);
        quick.addView(UiWidgets.actionRow(this, tokens, null,
                "打开 Gemini 应用", "仅打开已校验应用，不唤起悬窗或自动收音", null, true,
                () -> startActivity(new Intent(this, AssistantShortcut.class)
                        .setAction(Intent.ACTION_MAIN).putExtra("chat", false))));
        quick.addView(UiWidgets.divider(this, tokens));
        quick.addView(UiWidgets.actionRow(this, tokens, null,
                "运行诊断与恢复", "检查无障碍连接、默认助手与后台状态", null, true,
                () -> RecoveryPanel.show(this)));
        panel.addView(quick);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "首次配置向导"));
        LinearLayout guideCard = UiWidgets.card(this, tokens);
        guideToggle = new TextView(this);
        guideToggle.setTextSize(14.5f);
        guideToggle.setTypeface(Typeface.create("sans-serif-medium", 0));
        guideToggle.setTextColor(colors.ink);
        guideToggle.setMinimumHeight(dp(UiTokens.MIN_TOUCH_DP));
        guideToggle.setGravity(Gravity.CENTER_VERTICAL);
        guideToggle.setPadding(dp(14), dp(10), dp(14), dp(10));
        guideToggle.setBackground(UiWidgets.ripple(this, 0x00000000, 0, 0, tokens.ripple));
        guideToggle.setOnClickListener(v -> {
            boolean currentlyOpen = guideBody.getVisibility() == View.VISIBLE;
            guideOverride = !currentlyOpen;
            reconcileUi();
        });
        guideCard.addView(guideToggle);
        guideBody = new LinearLayout(this);
        guideBody.setOrientation(LinearLayout.VERTICAL);
        guideCard.addView(guideBody);
        panel.addView(guideCard);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "日常开关"));
        LinearLayout daily = UiWidgets.card(this, tokens);
        masterBox = UiWidgets.switchRow(this, tokens, daily,
                "启用小V桥接", "关闭时仅停用自动收音、智慧识屏与搜索条，保留独立画圈磁贴与双击电源",
                true, (v, on) -> {
                    if (bindingUi) return;
                    BridgePrefs.setMasterEnabled(this, on);
                    lastRequestFeedback = null;
                    refreshSoon();
                });
        daily.addView(UiWidgets.divider(this, tokens));
        dismissBox = UiWidgets.switchRow(this, tokens, daily,
                "自动关闭小V浮层", "默认关闭；优先点击已核验的面板背景，OriginOS 6 建议开启以防小V遮挡",
                true, (v, on) -> {
                    if (bindingUi) return;
                    SharedPreferences.Editor ed = state.edit().putBoolean("dismiss", on);
                    if (!on) ed.putBoolean("panelBack", false);
                    ed.apply();
                });
        daily.addView(UiWidgets.divider(this, tokens));
        chatBox = UiWidgets.switchRow(this, tokens, daily,
                "改为打开 ChatGPT 官方应用", "此模式下不唤起悬窗，也不自动点击麦克风，由你在应用内手动发起语音",
                false, (v, on) -> {
                    if (bindingUi) return;
                    SharedPreferences.Editor ed = state.edit().putBoolean("chatgpt", on);
                    if (on) ed.putBoolean("mic", false);
                    ed.apply();
                });
        daily.addView(UiWidgets.divider(this, tokens));
        blockedSlot = new LinearLayout(this);
        blockedSlot.setOrientation(LinearLayout.VERTICAL);
        daily.addView(blockedSlot);
        panel.addView(daily);

        UiWidgets.addGap(this, panel, UiTokens.GAP);
        LinearLayout advCard = UiWidgets.card(this, tokens);
        advToggle = new TextView(this);
        advToggle.setTextSize(15);
        advToggle.setTypeface(Typeface.create("sans-serif-medium", 0));
        advToggle.setTextColor(colors.ink);
        advToggle.setMinimumHeight(dp(UiTokens.MIN_TOUCH_DP));
        advToggle.setGravity(Gravity.CENTER_VERTICAL);
        advToggle.setPadding(dp(14), dp(10), dp(14), dp(10));
        advToggle.setBackground(UiWidgets.ripple(this, 0x00000000, 0, 0, tokens.ripple));
        advToggle.setOnClickListener(v -> {
            advExpanded = !advExpanded;
            updateAdvVisibility();
        });
        advCard.addView(advToggle);

        advBody = new LinearLayout(this);
        advBody.setOrientation(LinearLayout.VERTICAL);
        advBody.addView(UiWidgets.divider(this, tokens));
        backBox = UiWidgets.switchRow(this, tokens, advBody,
                "小V仍遮挡时尝试一次系统返回", "焦点突变时可能误退其他应用，关闭自动关闭会同时停用",
                true, (v, on) -> {
                    if (bindingUi) return;
                    state.edit().putBoolean("panelBack", on).apply();
                });
        advBody.addView(UiWidgets.divider(this, tokens));
        micBox = UiWidgets.switchRow(this, tokens, advBody,
                "可选 · 自动点击麦克风", "默认关闭。建议先用 Gemini 原生收音；关闭此项后 Gemini 仍可能独立使用麦克风，本应用不申请录音权限",
                true, (v, on) -> {
                    if (bindingUi) return;
                    state.edit().putBoolean("mic", on).apply();
                });
        advBody.addView(UiWidgets.divider(this, tokens));
        resumeBox = UiWidgets.switchRow(this, tokens, advBody,
                "重启后沿用桥接与自动操作开关", "依赖系统重连无障碍，不会自动授予任何权限",
                true, (v, on) -> {
                    if (bindingUi) return;
                    state.edit().putBoolean("resume", on).apply();
                });
        advBody.addView(UiWidgets.divider(this, tokens));
        advBody.addView(UiWidgets.actionRow(this, tokens, null,
                "小V 唤醒诊断（仅内存，2 分钟）", "仅记录窗口类名、事件类型、延迟分组与处理阶段；再次点击清空", null, true,
                () -> {
                    if (BridgeService.trace.active(android.os.SystemClock.elapsedRealtime())) {
                        BridgeService.clearTrace();
                        Toast.makeText(this, "诊断已停止并清空", Toast.LENGTH_SHORT).show();
                    } else if (BridgeService.connected && state.getBoolean("on", false)) {
                        BridgeService.beginTrace();
                        Toast.makeText(this, "已开启 2 分钟内存诊断，再次点击清空", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "请先连接无障碍并开启桥接", Toast.LENGTH_SHORT).show();
                    }
                }));
        advBody.addView(UiWidgets.divider(this, tokens));
        advBody.addView(UiWidgets.actionRow(this, tokens, null,
                "查看系统电池优化设置", "若待机后唤醒失效，可检查自启动与后台耗电管理", null, true,
                () -> UiGuards.openSettings(this,
                        new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                        "请在系统设置中查看后台耗电管理")));
        advBody.addView(UiWidgets.divider(this, tokens));

        monitorStatus = new TextView(this);
        monitorStatus.setTextSize(12.5f);
        monitorStatus.setTextColor(colors.muted);
        monitorStatus.setPadding(dp(14), dp(10), dp(14), dp(6));
        advBody.addView(monitorStatus);

        LinearLayout accessWrap = new LinearLayout(this);
        accessWrap.setOrientation(LinearLayout.VERTICAL);
        accessWrap.setPadding(dp(14), dp(4), dp(14), dp(14));
        LinearLayout controls = new LinearLayout(this);
        accessWrap.addView(controls);
        access = new AccessPanel(this, tokens, accessWrap, controls, () -> {
            reconcileUi();
            refreshSoon();
        });
        advBody.addView(accessWrap);

        advCard.addView(advBody);
        panel.addView(advCard);
        updateAdvVisibility();

        setContentView(UiWidgets.wrapScroll(this, panel, true));
        reconcileUi();
    }

    @Override protected void onStart() {
        super.onStart();
        if (state == null) return;
        state.registerOnSharedPreferenceChangeListener(prefsListener);
        BootPolicy.apply(this, state);
        reconcileUi();
    }

    @Override protected void onStop() {
        if (state != null) state.unregisterOnSharedPreferenceChangeListener(prefsListener);
        if (heroSlot != null) heroSlot.removeCallbacks(refreshStatus);
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        if (state == null) return;
        BootPolicy.apply(this, state);
        BridgePrefs.clearStaleVtouch(this, BridgeService.version(this));
        reconcileUi();
        refreshSoon();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("advExpanded", advExpanded);
        if (guideOverride != null) out.putBoolean("guideOverride", guideOverride);
    }

    @Override protected void onDestroy() {
        if (access != null) access.close();
        super.onDestroy();
    }

    private void updateAdvVisibility() {
        advBody.setVisibility(advExpanded ? View.VISIBLE : View.GONE);
        advToggle.setText("高级设置（默认关闭）" + (advExpanded ? " · 收起 ▴" : " · 展开 ▾"));
    }

    private void reconcileUi() {
        if (state == null || isFinishing() || isDestroyed()) return;
        boolean on = state.getBoolean("on", false);
        boolean chatgpt = state.getBoolean("chatgpt", false);
        boolean dismiss = state.getBoolean("dismiss", false);
        boolean back = state.getBoolean("panelBack", false);
        boolean mic = state.getBoolean("mic", false);
        boolean resume = state.getBoolean("resume", false);
        int blockedCount = BridgePrefs.readBlocked(state).size();
        boolean blockedGoogle = BridgePrefs.blockedHasGoogle(state);
        boolean googleSelected = !chatgpt && GoogleSession.selected(this);
        boolean overlaySupported = OverlayPolicy.supported(
                android.os.Build.VERSION.SDK_INT, android.os.Build.MODEL, false);
        OverlayObservation.State obs = BridgeService.overlay.read(android.os.SystemClock.elapsedRealtime());
        Boolean enabledInSettings = !BridgeService.connected ? RecoveryPanel.accessibilityEnabled(this) : null;

        bindingUi = true;
        try {
            masterBox.setChecked(on);
            chatBox.setChecked(chatgpt);
            dismissBox.setChecked(dismiss);
            UiWidgets.setSwitchEnabled(backBox, dismiss);
            backBox.setChecked(dismiss && back);
            UiWidgets.setSwitchEnabled(micBox, on && !chatgpt);
            micBox.setChecked(on && !chatgpt && mic);
            resumeBox.setChecked(resume);
        } finally {
            bindingUi = false;
        }

        SetupStepper.Snapshot snap = SetupStepper.evaluate(on, BridgeService.connected,
                BridgeService.configuring, BridgeService.configurationFailed,
                enabledInSettings, chatgpt, googleSelected, blockedGoogle, obs, overlaySupported);

        heroSlot.removeAllViews();
        String secondLine = lastRequestFeedback != null ? lastRequestFeedback : snap.overlayLine;
        String extra = "前台通知：" + (BridgeMonitor.running ? "运行中" : "未运行")
                + " · " + RecoveryPanel.battery(this);
        heroSlot.addView(UiWidgets.statusCard(this, tokens, snap.tone,
                snap.bridgeLine, secondLine, extra,
                snap.primaryLabel, () -> runPrimary(snap.primaryAction)));

        boolean showGuide = guideOverride != null ? guideOverride : !snap.guideCollapsedByDefault;
        guideToggle.setText((snap.configured ? "配置步骤（已完成）" : "配置步骤")
                + (showGuide ? " · 收起 ▴" : " · 展开 ▾"));
        guideBody.setVisibility(showGuide ? View.VISIBLE : View.GONE);
        guideBody.removeAllViews();
        if (showGuide) {
            for (int i = 0; i < snap.steps.length; i++) {
                guideBody.addView(UiWidgets.divider(this, tokens));
                guideBody.addView(stepRow(snap.steps[i], i + 1));
            }
            if (!snap.configured) {
                Button skip = UiWidgets.secondaryButton(this, tokens, "稍后设置", () -> {
                    guideOverride = false;
                    reconcileUi();
                });
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                slp.setMargins(dp(14), dp(8), dp(14), dp(12));
                guideBody.addView(skip, slp);
            }
        }

        blockedSlot.removeAllViews();
        blockedSlot.addView(UiWidgets.actionRow(this, tokens, null,
                "应用排除名单", "独立隐私保护编辑页，主设置不展示具体包名",
                "已排除 " + blockedCount + " 项", true,
                () -> startActivity(new Intent(this, BlockedAppsActivity.class))));

        String recent = AssistantDispatch.recent();
        monitorStatus.setText("前台通知：" + (BridgeMonitor.running ? "运行中（停止通知保留桥接，暂停会关闭桥接）" : "未运行")
                + (recent == null || recent.isEmpty() ? "" : recent));
        if (access != null) access.refresh();
    }

    private View stepRow(SetupStepper.Step step, int number) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        row.setMinimumHeight(dp(UiTokens.MIN_ROW_DP));
        row.setPadding(dp(14), dp(10), dp(14), dp(10));

        TextView badge = new TextView(this);
        badge.setGravity(Gravity.CENTER);
        badge.setTextSize(12);
        badge.setTypeface(Typeface.create("sans-serif-medium", 0));
        int bg, fg, stroke;
        String sym;
        if (step.state == SetupStepper.StepState.DONE) {
            bg = tokens.okBg; fg = tokens.okInk; stroke = tokens.okBorder; sym = "✓";
        } else if (step.state == SetupStepper.StepState.ERROR) {
            bg = tokens.errBg; fg = tokens.errInk; stroke = tokens.errBorder; sym = "!";
        } else if (step.state == SetupStepper.StepState.ACTIVE) {
            bg = colors.accent; fg = colors.onAccent; stroke = colors.accent; sym = String.valueOf(number);
        } else {
            bg = tokens.surfaceSoft; fg = colors.muted; stroke = tokens.divider; sym = String.valueOf(number);
        }
        badge.setText(sym);
        badge.setTextColor(fg);
        badge.setBackground(UiWidgets.rounded(this, bg, stroke, 99));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(24), dp(24));
        blp.topMargin = dp(2);
        blp.rightMargin = dp(10);
        row.addView(badge, blp);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(step.title);
        t.setTextSize(15);
        t.setTypeface(Typeface.create("sans-serif-medium", 0));
        t.setTextColor(colors.ink);
        body.addView(t);
        TextView d = new TextView(this);
        d.setText(step.detail);
        d.setTextSize(12.5f);
        d.setTextColor(colors.muted);
        d.setPadding(0, dp(2), 0, 0);
        body.addView(d);
        row.addView(body, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private void runPrimary(SetupStepper.PrimaryAction action) {
        switch (action) {
            case RETRY_CONFIG:
                lastRequestFeedback = null;
                BridgeService.retryConfiguration();
                reconcileUi();
                refreshSoon();
                break;
            case OPEN_BLOCKED:
                startActivity(new Intent(this, BlockedAppsActivity.class));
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
                lastRequestFeedback = null;
                reconcileUi();
                refreshSoon();
                break;
            case OPEN_CHATGPT:
                startActivity(new Intent(this, AssistantShortcut.class)
                        .setAction(Intent.ACTION_MAIN).putExtra("chat", true));
                break;
            case TEST_OVERLAY:
                if (BridgePrefs.blockedHasGoogle(state)) {
                    Toast.makeText(this, "Google 已在排除名单中", Toast.LENGTH_SHORT).show();
                    return;
                }
                VoiceOverlay36.Result result = BridgeService.requestOverlay(this);
                lastRequestFeedback = OverlayResultText.fromRequestName(result.name());
                heroSlot.removeCallbacks(refreshStatus);
                reconcileUi();
                refreshSoon();
                break;
            default:
                RecoveryPanel.show(this);
                break;
        }
    }
}
