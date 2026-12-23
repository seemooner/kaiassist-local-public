package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.content.*;
import android.os.*;
import android.view.WindowManager;
import android.widget.*;

public final class BatteryPanel extends ThemedActivity {
    private TextView reading;
    private CheckBox awake;
    private final BroadcastReceiver battery = new BroadcastReceiver() {
        @Override public void onReceive(Context c,Intent i) {
            if (!Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) return;
            reading.setText(BatteryReading.display(i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),
                    i.getIntExtra(BatteryManager.EXTRA_SCALE,0),i.getIntExtra(BatteryManager.EXTRA_STATUS,1),
                    i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE),
                    i.getIntExtra(BatteryManager.EXTRA_VOLTAGE,0)));
        }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setTitle("充电监控");
        LinearLayout panel = new LinearLayout(this);
        int pad = (int)(24*getResources().getDisplayMetrics().density);
        panel.setPadding(pad,pad,pad,pad);
        panel.setOrientation(LinearLayout.VERTICAL);
        reading = new TextView(this);
        reading.setTextSize(23);
        reading.setText("等待系统电池数据");
        panel.addView(reading);
        awake = new CheckBox(this);
        awake.setText("仅在此页保持屏幕常亮");
        awake.setOnCheckedChangeListener((v,on) -> {
            if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        });
        panel.addView(awake);
        TextView note = new TextView(this);
        note.setText("数据来自系统电池状态，随系统更新。离开此页即停止监控并关闭常亮。");
        panel.addView(note);
        setContentView(panel);
    }
    @Override protected void onStart() {
        super.onStart();
        registerReceiver(battery,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }
    @Override protected void onStop() {
        awake.setChecked(false);
        unregisterReceiver(battery);
        super.onStop();
    }
}
