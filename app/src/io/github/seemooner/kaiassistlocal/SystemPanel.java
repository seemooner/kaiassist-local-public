package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowManager;
import android.widget.*;

public final class SystemPanel extends ThemedActivity {
    private TextView values;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("私人 DNS 与辅助定位");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(20*getResources().getDisplayMetrics().density);
        panel.setPadding(pad,pad,pad,pad);
        values = new TextView(this);
        values.setTextSize(17);
        panel.addView(values);
        add(panel,"打开私人 DNS 设置","android.settings.PRIVATE_DNS_SETTINGS",Settings.ACTION_WIRELESS_SETTINGS);
        add(panel,"打开定位设置",Settings.ACTION_LOCATION_SOURCE_SETTINGS,Settings.ACTION_SETTINGS);
        TextView info = new TextView(this);
        info.setText("仅显示系统公开的配置值，不代表服务器可用或设置已经生效。若系统没有独立入口，请在设置中搜索“私人 DNS”或“定位”。本页不读取位置、不测试网络、不写入系统设置。");
        panel.addView(info);
        ScrollView scroll = new ScrollView(this);
        scroll.setFilterTouchesWhenObscured(true);
        scroll.addView(panel);
        setContentView(scroll);
    }

    private String read(String key) {
        try {
            String value = Settings.Global.getString(getContentResolver(),key);
            return value == null || value.isEmpty() ? "未提供" : value;
        } catch (SecurityException restricted) { return "系统限制读取"; }
    }

    @Override protected void onResume() {
        super.onResume();
        String mode=read("private_dns_mode");
        if ("off".equals(mode)) mode="关闭";
        else if ("opportunistic".equals(mode)) mode="自动";
        else if ("hostname".equals(mode)) mode="指定主机";
        String agps=read("assisted_gps_enabled");
        values.setText("私人 DNS 模式 · "+mode+"\n已配置主机 · "+read("private_dns_specifier")
                +"\n\n辅助 GPS · "+("1".equals(agps)?"开启":"0".equals(agps)?"关闭":agps)
                +"\nSUPL 主机 · "+read("assisted_gps_supl_host")+"\nSUPL 端口 · "+read("assisted_gps_supl_port")
                +"\n时间服务器 · "+read("ntp_server")+"\n");
    }

    private void add(LinearLayout panel,String label,String action,String fallback) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(v -> {
            for (String candidate : new String[]{action,fallback}) {
                try {
                    startActivity(new Intent(candidate).setPackage("com.android.settings"));
                    return;
                } catch (android.content.ActivityNotFoundException | SecurityException ignored) { }
            }
            Toast.makeText(this,"请手动进入系统设置",Toast.LENGTH_SHORT).show();
        });
        panel.addView(b);
    }
}
