package io.github.seemooner.kaiassistlocal;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowManager;
import android.widget.*;
import java.util.Date;

public final class PrivacyPanel extends ThemedActivity {
    private LinearLayout panel;
    private TextView history, status;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("隐私与权限");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20),0,dp(20),dp(28));
        heading(panel,"屏幕分享");
        SharedPreferences privacy = getSharedPreferences("privacy",MODE_PRIVATE);
        CheckBox ask = new CheckBox(this);
        ask.setText("点击画圈搜索磁贴后再次询问");
        ask.setChecked(privacy.getBoolean("askTile",false));
        ask.setOnCheckedChangeListener((v,on) -> privacy.edit().putBoolean("askTile",on).apply());
        panel.addView(ask);
        note("画圈搜索可能向 Google 提供截图和屏幕内容。此开关只影响磁贴。双击电源键始终询问，长按搜索条和智慧识屏开启后可直接触发。");
        button("管理桥接和画圈搜索",() -> startActivity(new Intent(this,BridgeSettings.class)));
        heading(panel,"系统访问");
        status = note("");
        note("关闭应用内功能不会撤销系统授权。更换或恢复默认助手、重新启用无障碍均需在系统设置手动完成。");
        button("选择默认数字助理",() -> settings(Settings.ACTION_VOICE_INPUT_SETTINGS,Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
        button("管理无障碍服务",() -> settings(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        button("管理通知使用权",() -> settings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        heading(panel,"本地错误摘要");
        CheckBox save = new CheckBox(this);
        save.setText("记录助手、画圈搜索和图片读取失败");
        save.setChecked(Diagnostics.enabled(this));
        save.setOnCheckedChangeListener((v,on) -> Diagnostics.enable(this,on));
        panel.addView(save);
        note("仅保存时间和错误类别，最多 128 条。打开首页、查看或写入时清理满 7 天的记录。关闭后停止记录，已有摘要可单独清空。");
        button("清空错误摘要",() -> UiGuards.protect(new AlertDialog.Builder(this)
                .setTitle("清空全部本地错误摘要？").setNegativeButton("取消",null)
                .setPositiveButton("清空",(d,w) -> { Diagnostics.clear(this); refresh(); }).show(),true));
        history = note("");
        ScrollView scroll = new ScrollView(this);
        scroll.setFilterTouchesWhenObscured(true);
        scroll.addView(panel);
        setContentView(scroll);
    }

    private void settings(String... actions) {
        for (String action : actions) {
            try {
                startActivity(new Intent(action).setPackage("com.android.settings"));
                return;
            } catch (ActivityNotFoundException | SecurityException unavailable) { }
        }
        Toast.makeText(this,"请手动打开系统设置",0).show();
    }

    private TextView note(String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(15);
        v.setTextColor(colors.muted);
        v.setPadding(0,dp(6),0,dp(10));
        panel.addView(v);
        return v;
    }

    private void button(String text,Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(v -> action.run());
        panel.addView(b);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        String badges = getSharedPreferences("badges",MODE_PRIVATE).getBoolean("enabled",false) ? "已开启" : "已关闭";
        status.setText("无障碍服务" + (BridgeService.connected ? "已连接" : "未连接") + " · 应用内角标统计" + badges);
        String[] records = Diagnostics.update(this,null).split("\n");
        StringBuilder text = new StringBuilder();
        for (int i=records.length-1;i>=0;i--) {
            if (records[i].isEmpty()) continue;
            String[] parts = records[i].split(":");
            Date date = new Date(Long.parseLong(parts[0]));
            text.append(android.text.format.DateFormat.format("MM-dd HH:mm",date))
                    .append("  ").append(ErrorHistory.Kind.valueOf(parts[1]).label).append('\n');
        }
        history.setText(text.length()==0 ? "没有错误摘要" : text);
    }
}
