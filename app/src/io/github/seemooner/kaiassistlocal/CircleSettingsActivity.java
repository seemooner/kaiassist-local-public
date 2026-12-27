package io.github.seemooner.kaiassistlocal;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

/** Dedicated Circle-to-Search settings screen separated from BridgeSettings (no FLAG_SECURE needed). */
public final class CircleSettingsActivity extends ThemedActivity {
    private static final String[] SIDES = {"居中", "靠左", "靠右"};
    private static final Runnable expire = () -> BridgeService.calibration.active(SystemClock.uptimeMillis());

    private SharedPreferences state;
    private Switch circleBox, pillBox, raisedBox, powerBox, touchBox;
    private TextView posValue;
    private UiWidgets.PillPreview preview;
    private final Button[] sideButtons = new Button[SIDES.length];
    private Button learnBtn;
    private boolean bindingUi;

    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (p, key) -> runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) reconcileUi();
            });

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setTitle("画圈搜索");
        state = BridgePrefs.prefs(this);
        BootPolicy.apply(this, state);
        BridgePrefs.clearStaleVtouch(this, BridgeService.version(this));

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        panel.addView(UiWidgets.pageHeader(this, tokens, "画圈搜索", null, false, false));
        panel.addView(UiWidgets.riskBanner(this, tokens,
                "屏幕分享提示：触发画圈搜索后，系统可能将当前屏幕截图与上下文发送给 Google 云端。处理敏感信息前请先关闭相关入口。"));
        UiWidgets.addGap(this, panel, UiTokens.GAP);

        LinearLayout masterCard = UiWidgets.card(this, tokens);
        circleBox = UiWidgets.switchRow(this, tokens, masterCard,
                "启用画圈搜索", "关闭时停用双击电源、搜索条与智慧识屏",
                true, (v, on) -> {
                    if (bindingUi) return;
                    BridgePrefs.setCircleEnabled(this, on);
                    reconcileUi();
                });
        panel.addView(masterCard);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "独立入口"));

        // 1. Quick Settings Tile (no Accessibility needed)
        LinearLayout tileCard = UiWidgets.card(this, tokens);
        LinearLayout tileHead = new LinearLayout(this);
        tileHead.setOrientation(LinearLayout.VERTICAL);
        tileHead.setPadding(dp(14), dp(12), dp(14), dp(10));
        TextView tt = titleText("控制中心磁贴");
        TextView td = descText("添加磁贴不会自动开启画圈或分享屏幕。无障碍连接时发射前会核验前台排除名单；未连接且已配置排除名单时自动要求单次确认，也可在隐私设置开启每次询问。");
        tileHead.addView(tt);
        tileHead.addView(td);
        LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tagLp.topMargin = dp(6);
        tileHead.addView(UiWidgets.badge(this, tokens, "无需无障碍", true, false), tagLp);
        tileCard.addView(tileHead);
        tileCard.addView(UiWidgets.divider(this, tokens));
        LinearLayout tileBtnWrap = new LinearLayout(this);
        tileBtnWrap.setPadding(dp(14), dp(10), dp(14), dp(12));
        tileBtnWrap.addView(UiWidgets.secondaryButton(this, tokens, "添加画圈搜索到控制中心",
                () -> CircleTile.offer(this)),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tileCard.addView(tileBtnWrap);
        panel.addView(tileCard);

        UiWidgets.addGap(this, panel, UiTokens.GAP);

        // 2. Navigation Bar Long-Press Pill (pure in-window schematic preview)
        LinearLayout pillCard = UiWidgets.card(this, tokens);
        LinearLayout pillBadgeWrap = new LinearLayout(this);
        pillBadgeWrap.setOrientation(LinearLayout.VERTICAL);
        pillBadgeWrap.setPadding(dp(14), dp(12), dp(14), dp(4));
        pillBadgeWrap.addView(titleText("导航栏长按搜索条"));
        pillBadgeWrap.addView(descText("按住约半秒直接请求分享当前屏幕；需先开启小V桥接与画圈搜索。"));
        pillBadgeWrap.addView(UiWidgets.badge(this, tokens, "需无障碍 · 不弹窗确认", false, true), tagLp);
        pillCard.addView(pillBadgeWrap);

        pillBox = UiWidgets.switchRow(this, tokens, pillCard,
                "显示长按搜索条", "触发前会检查单一未被排除窗口，遇到敏感内容请先关闭",
                true, (v, on) -> {
                    if (bindingUi) return;
                    if (on && (!state.getBoolean("circle", false) || !state.getBoolean("on", false))) {
                        bindingUi = true;
                        try { v.setChecked(false); } finally { bindingUi = false; }
                        Toast.makeText(this, "请先开启小V桥接和画圈搜索", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    state.edit().putBoolean("pill", on).apply();
                });
        pillCard.addView(UiWidgets.divider(this, tokens));
        raisedBox = UiWidgets.switchRow(this, tokens, pillCard,
                "上移一档", "避免与底部系统手势区域重叠",
                true, (v, on) -> {
                    if (bindingUi) return;
                    state.edit().putBoolean("raisedPill", on).apply();
                    updatePreview();
                });
        pillCard.addView(UiWidgets.divider(this, tokens));

        LinearLayout posWrap = new LinearLayout(this);
        posWrap.setOrientation(LinearLayout.VERTICAL);
        posWrap.setPadding(dp(14), dp(10), dp(14), dp(12));
        preview = new UiWidgets.PillPreview(this, tokens);
        posWrap.addView(preview.view);

        LinearLayout sideRow = new LinearLayout(this);
        sideRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams sRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sRowLp.topMargin = dp(10);
        for (int i = 0; i < SIDES.length; i++) {
            final int side = i;
            Button btn = UiWidgets.secondaryButton(this, tokens, SIDES[i], () -> {
                state.edit().putInt("pillSide", side).apply();
                updatePreview();
            });
            sideButtons[i] = btn;
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) blp.leftMargin = dp(6);
            sideRow.addView(btn, blp);
        }
        posWrap.addView(sideRow, sRowLp);

        posValue = descText("");
        posValue.setPadding(0, dp(6), 0, 0);
        posWrap.addView(posValue);
        pillCard.addView(posWrap);
        panel.addView(pillCard);

        UiWidgets.addGap(this, panel, UiTokens.GAP);

        // 3. Double Power Entry (always confirms)
        LinearLayout powerCard = UiWidgets.card(this, tokens);
        LinearLayout powerHead = new LinearLayout(this);
        powerHead.setOrientation(LinearLayout.VERTICAL);
        powerHead.setPadding(dp(14), dp(12), dp(14), dp(4));
        powerHead.addView(titleText("双击电源键入口"));
        powerHead.addView(descText("可能影响系统钱包快捷方式；触发前始终弹出确认框。"));
        powerHead.addView(UiWidgets.badge(this, tokens, "无需无障碍 · 始终确认", false, false), tagLp);
        powerCard.addView(powerHead);
        powerBox = UiWidgets.switchRow(this, tokens, powerCard,
                "提供双击电源键候选入口", "需先开启画圈搜索总开关",
                true, (v, on) -> {
                    if (bindingUi) return;
                    if (on && !state.getBoolean("circle", false)) {
                        bindingUi = true;
                        try { v.setChecked(false); } finally { bindingUi = false; }
                        Toast.makeText(this, "请先开启画圈搜索", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    DoublePower.enable(getApplicationContext(), on);
                });
        panel.addView(powerCard);

        UiWidgets.addGap(this, panel, UiTokens.GAP);

        // 4. Vtouch Calibration (experimental)
        LinearLayout vtCard = UiWidgets.card(this, tokens);
        LinearLayout vtHead = new LinearLayout(this);
        vtHead.setOrientation(LinearLayout.VERTICAL);
        vtHead.setPadding(dp(14), dp(12), dp(14), dp(4));
        vtHead.addView(titleText("智慧识屏联动（实验性）"));
        vtHead.addView(descText("开启桥接与画圈搜索后，在 30 秒内触发一次智慧识屏并返回确认窗口类名。只保存在本地，版本变更时自动停用。"));
        vtHead.addView(UiWidgets.badge(this, tokens, "需无障碍 · 30 秒校准", false, true), tagLp);
        vtCard.addView(vtHead);

        touchBox = UiWidgets.switchRow(this, tokens, vtCard,
                "智慧识屏自动转画圈搜索", "启用后会在匹配时请求 Google 处理屏幕内容与截图",
                true, (v, on) -> {
                    if (bindingUi) return;
                    if (on && (!state.getBoolean("on", false) || !state.getBoolean("circle", false)
                            || state.getLong("vtVersion", 0) <= 0
                            || state.getLong("vtVersion", 0) != BridgeService.version(this))) {
                        bindingUi = true;
                        try { v.setChecked(false); } finally { bindingUi = false; }
                        Toast.makeText(this, "请先开启桥接和画圈搜索，并完成当前版本校准", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    state.edit().putBoolean("vtouch", on).apply();
                });
        vtCard.addView(UiWidgets.divider(this, tokens));
        LinearLayout vtBtns = new LinearLayout(this);
        vtBtns.setOrientation(LinearLayout.VERTICAL);
        vtBtns.setPadding(dp(14), dp(10), dp(14), dp(12));
        learnBtn = UiWidgets.secondaryButton(this, tokens, "开始 30 秒校准", this::startCalibration);
        vtBtns.addView(learnBtn);
        UiWidgets.addGap(this, vtBtns, 8);
        vtBtns.addView(UiWidgets.secondaryButton(this, tokens, "检查并确认候选窗口", this::confirmCalibration));
        vtCard.addView(vtBtns);
        panel.addView(vtCard);

        UiWidgets.addGap(this, panel, 16);
        panel.addView(UiWidgets.secondaryButton(this, tokens, "打开无个人信息画圈示例页",
                () -> startActivity(new Intent(this, CircleDemoActivity.class))));

        setContentView(UiWidgets.wrapScroll(this, panel, true));
        reconcileUi();
    }

    @Override protected void onStart() {
        super.onStart();
        state.registerOnSharedPreferenceChangeListener(prefsListener);
        BootPolicy.apply(this, state);
        BridgePrefs.clearStaleVtouch(this, BridgeService.version(this));
        reconcileUi();
    }

    @Override protected void onStop() {
        state.unregisterOnSharedPreferenceChangeListener(prefsListener);
        if (learnBtn != null) learnBtn.removeCallbacks(expire);
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        BootPolicy.apply(this, state);
        BridgePrefs.clearStaleVtouch(this, BridgeService.version(this));
        reconcileUi();
    }

    private void reconcileUi() {
        if (isFinishing() || isDestroyed()) return;
        boolean circle = state.getBoolean("circle", false);
        boolean master = state.getBoolean("on", false);
        bindingUi = true;
        try {
            circleBox.setChecked(circle);
            UiWidgets.setSwitchEnabled(pillBox, circle && master);
            pillBox.setChecked(state.getBoolean("pill", false) && circle && master);
            raisedBox.setChecked(state.getBoolean("raisedPill", false));
            UiWidgets.setSwitchEnabled(powerBox, circle);
            powerBox.setChecked(circle && DoublePower.enabled(this));
            UiWidgets.setSwitchEnabled(touchBox, circle && master);
            touchBox.setChecked(state.getBoolean("vtouch", false) && circle && master);
        } finally {
            bindingUi = false;
        }
        updatePreview();
    }

    private void updatePreview() {
        int side = PillPlacement.side(state.getInt("pillSide", 0));
        boolean raised = state.getBoolean("raisedPill", false);
        preview.update(this, side, raised);
        posValue.setText("当前位置：" + SIDES[side] + " · " + (raised ? "上移一档" : "默认高度"));
        for (int i = 0; i < sideButtons.length; i++) {
            Button btn = sideButtons[i];
            if (btn == null) continue;
            boolean active = i == side;
            btn.setBackground(UiWidgets.ripple(this,
                    active ? tokens.okBg : tokens.surfaceSoft,
                    active ? tokens.base.accent : tokens.divider,
                    UiTokens.BTN_RADIUS, tokens.ripple));
            btn.setTextColor(active ? tokens.okInk : tokens.base.ink);
            btn.setTypeface(active ? Typeface.create("sans-serif-medium", 0) : Typeface.DEFAULT);
            btn.setSelected(active);
            btn.setContentDescription(SIDES[i]);
        }
    }

    private void startCalibration() {
        if (!BridgeService.connected || !state.getBoolean("on", false) || !state.getBoolean("circle", false)) {
            Toast.makeText(this, "需要无障碍连接、桥接和画圈搜索开关", Toast.LENGTH_SHORT).show();
            return;
        }
        bindingUi = true;
        try { touchBox.setChecked(false); } finally { bindingUi = false; }
        state.edit().putBoolean("vtouch", false).apply();
        BridgeService.calibration.begin(SystemClock.uptimeMillis());
        learnBtn.removeCallbacks(expire);
        learnBtn.postDelayed(expire, 30000);
        Toast.makeText(this, "请触发一次智慧识屏，再返回确认", Toast.LENGTH_SHORT).show();
    }

    private void confirmCalibration() {
        long version = BridgeService.version(this);
        String name = BridgeService.calibration.peek(SystemClock.uptimeMillis(), version);
        if (name == null) {
            Toast.makeText(this, "没有有效候选，请重新校准", Toast.LENGTH_SHORT).show();
            return;
        }
        UiGuards.protect(new AlertDialog.Builder(this).setTitle("确认这是智慧识屏窗口？")
                .setMessage(name).setNegativeButton("取消", null)
                .setPositiveButton("保存", (d, w) -> {
                    if (version != BridgeService.version(this) || !name.equals(BridgeService.calibration.peek(
                            SystemClock.uptimeMillis(), version))) {
                        Toast.makeText(this, "校准已失效", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    state.edit().putString("vtClass", name).putLong("vtVersion", version).apply();
                    BridgeService.calibration.clear();
                    Toast.makeText(this, "已保存，请手动启用", Toast.LENGTH_SHORT).show();
                }).show(), true);
    }

    private TextView titleText(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(15.5f);
        tv.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        tv.setTextColor(colors.ink);
        return tv;
    }

    private TextView descText(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTextColor(colors.muted);
        tv.setLineSpacing(dp(2), 1f);
        tv.setPadding(0, dp(2), 0, 0);
        return tv;
    }
}
