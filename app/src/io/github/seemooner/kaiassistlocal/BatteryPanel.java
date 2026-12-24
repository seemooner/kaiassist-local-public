package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.view.WindowManager;
import android.widget.*;

public final class BatteryPanel extends ThemedActivity {
    private TextView reading;
    private Switch awake;
    private boolean bindingUi;
    private final BroadcastReceiver battery = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) return;
            reading.setText(BatteryReading.display(
                    i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                    i.getIntExtra(BatteryManager.EXTRA_SCALE, 0),
                    i.getIntExtra(BatteryManager.EXTRA_STATUS, 1),
                    i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE),
                    i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)));
        }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setTitle("充电监控");

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        LinearLayout card = UiWidgets.card(this, tokens);
        reading = new TextView(this);
        reading.setTextSize(21);
        reading.setTypeface(Typeface.create("sans-serif-medium", 0));
        reading.setTextColor(colors.ink);
        reading.setLineSpacing(dp(4), 1f);
        reading.setPadding(dp(16), dp(18), dp(16), dp(18));
        reading.setText("等待系统电池数据");
        card.addView(reading);
        card.addView(UiWidgets.divider(this, tokens));
        awake = UiWidgets.switchRow(this, tokens, card,
                "仅在此页保持屏幕常亮",
                "不影响系统休眠时间，离开此页后自动关闭",
                false, (v, on) -> {
                    if (bindingUi) return;
                    if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                });
        panel.addView(card);

        UiWidgets.addGap(this, panel, UiTokens.GAP);
        panel.addView(UiWidgets.infoBox(this, tokens,
                "数据来自系统电池广播，随系统更新。离开此页即停止监控并关闭常亮。"));

        setContentView(UiWidgets.wrapScroll(this, panel, false));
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
