package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.view.*;
import android.widget.*;

public final class BatteryPanel extends ThemedActivity {
    private TextView percentView, statePill, tempValue, voltValue;
    private View progressTrack, progressFill;
    private Switch awake;
    private boolean bindingUi;
    private final BroadcastReceiver battery = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) return;
            BatteryReading.Snapshot s = BatteryReading.parse(
                    i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                    i.getIntExtra(BatteryManager.EXTRA_SCALE, 0),
                    i.getIntExtra(BatteryManager.EXTRA_STATUS, 1),
                    i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE),
                    i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0));
            applySnapshot(s);
        }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        panel.addView(UiWidgets.pageHeader(this, tokens, "充电监控", null, false, false));

        // Hero battery card with big percentage + state pill + progress bar
        LinearLayout hero = UiWidgets.card(this, tokens);
        LinearLayout heroBody = new LinearLayout(this);
        heroBody.setOrientation(LinearLayout.VERTICAL);
        heroBody.setPadding(dp(16), dp(18), dp(16), dp(18));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        percentView = new TextView(this);
        percentView.setText("--%");
        percentView.setTextSize(38);
        percentView.setTypeface(Typeface.create("sans-serif-medium", 0));
        percentView.setTextColor(colors.ink);
        topRow.addView(percentView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statePill = UiWidgets.badge(this, tokens, "等待数据", false, false);
        topRow.addView(statePill);
        heroBody.addView(topRow);

        FrameLayout bar = new FrameLayout(this);
        bar.setBackground(UiWidgets.rounded(this, tokens.surfaceSoft, tokens.divider, 99));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(10));
        barLp.topMargin = dp(14);
        progressTrack = bar;
        progressFill = new View(this);
        progressFill.setBackground(UiWidgets.rounded(this, colors.accent, 0, 99));
        bar.addView(progressFill, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
        heroBody.addView(bar, barLp);
        hero.addView(heroBody);
        panel.addView(hero);

        UiWidgets.addGap(this, panel, UiTokens.GAP);

        // 2-column KPI metric tiles (stacks vertically on compact screens)
        boolean stack = UiWidgets.compact(this);
        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout tempTile = UiWidgets.metricTile(this, tokens, "电池温度", "—");
        tempValue = (TextView) tempTile.getChildAt(0);
        LinearLayout voltTile = UiWidgets.metricTile(this, tokens, "电池电压", "—");
        voltValue = (TextView) voltTile.getChildAt(0);
        if (stack) {
            metrics.addView(tempTile);
            UiWidgets.addGap(this, metrics, 10);
            metrics.addView(voltTile);
        } else {
            LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpL.rightMargin = dp(5);
            LinearLayout.LayoutParams lpR = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpR.leftMargin = dp(5);
            metrics.addView(tempTile, lpL);
            metrics.addView(voltTile, lpR);
        }
        panel.addView(metrics);

        UiWidgets.addGap(this, panel, UiTokens.GAP);
        LinearLayout keepCard = UiWidgets.card(this, tokens);
        awake = UiWidgets.switchRow(this, tokens, keepCard,
                "仅在此页保持屏幕常亮",
                "不影响系统休眠时间，离开此页后自动关闭",
                false, (v, on) -> {
                    if (bindingUi) return;
                    if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                });
        panel.addView(keepCard);

        UiWidgets.addGap(this, panel, UiTokens.GAP);
        panel.addView(UiWidgets.infoBox(this, tokens,
                "数据来自系统电池广播，随系统实时更新。离开此页即停止监控并清除常亮标记。"));

        setContentView(UiWidgets.wrapScroll(this, panel, false));
    }

    private void applySnapshot(BatteryReading.Snapshot s) {
        percentView.setText(s.percentText);
        statePill.setText(s.state);
        statePill.setTextColor(s.charging ? tokens.okInk : colors.muted);
        statePill.setBackground(UiWidgets.rounded(this,
                s.charging ? tokens.okBg : tokens.surfaceSoft,
                s.charging ? tokens.okBorder : tokens.divider, 99));
        tempValue.setText(s.temperatureText);
        voltValue.setText(s.voltageText);
        progressTrack.post(() -> {
            if (isFinishing() || isDestroyed()) return;
            int total = progressTrack.getWidth();
            int pct = s.percent < 0 ? 0 : Math.min(100, s.percent);
            ViewGroup.LayoutParams lp = progressFill.getLayoutParams();
            lp.width = Math.round(total * pct / 100f);
            progressFill.setLayoutParams(lp);
        });
    }

    @Override protected void onStart() {
        super.onStart();
        registerReceiver(battery, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    @Override protected void onStop() {
        bindingUi = true;
        try { awake.setChecked(false); } finally { bindingUi = false; }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        unregisterReceiver(battery);
        super.onStop();
    }
}
