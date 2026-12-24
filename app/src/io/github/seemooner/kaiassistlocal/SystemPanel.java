package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowManager;
import android.widget.*;

public final class SystemPanel extends ThemedActivity {
    private TextView dnsValues, gpsValues, compatValues;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("私人 DNS 与辅助定位");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "私人 DNS（只读）"));
        LinearLayout dnsCard = UiWidgets.card(this, tokens);
        dnsValues = paddedText();
        dnsCard.addView(dnsValues);
        dnsCard.addView(UiWidgets.divider(this, tokens));
        dnsCard.addView(UiWidgets.actionRow(this, tokens, null,
                "打开私人 DNS 设置", "在系统设置中自行查看或修改", null, true,
                () -> openSystem("android.settings.PRIVATE_DNS_SETTINGS", Settings.ACTION_WIRELESS_SETTINGS)));
        panel.addView(dnsCard);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "辅助定位（只读）"));
        LinearLayout gpsCard = UiWidgets.card(this, tokens);
        gpsValues = paddedText();
        gpsCard.addView(gpsValues);
        gpsCard.addView(UiWidgets.divider(this, tokens));
        gpsCard.addView(UiWidgets.actionRow(this, tokens, null,
                "打开定位设置", "在系统设置中自行查看或修改", null, true,
                () -> openSystem(Settings.ACTION_LOCATION_SOURCE_SETTINGS, Settings.ACTION_SETTINGS)));
        panel.addView(gpsCard);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "设备与功能兼容摘要"));
        LinearLayout compatCard = UiWidgets.card(this, tokens);
        compatValues = paddedText();
        compatCard.addView(compatValues);
        panel.addView(compatCard);

        UiWidgets.addGap(this, panel, UiTokens.GAP);
        panel.addView(UiWidgets.infoBox(this, tokens,
                "仅显示系统公开的配置值，不代表服务器可用或设置已生效。若系统没有独立入口，请在设置中搜索“私人 DNS”或“定位”。本页不读取位置、不测试网络、不写入系统设置。"));

        setContentView(UiWidgets.wrapScroll(this, panel, true));
    }

    private TextView paddedText() {
        TextView tv = new TextView(this);
        tv.setTextSize(14);
        tv.setTextColor(colors.ink);
        tv.setLineSpacing(dp(3), 1f);
        tv.setPadding(dp(14), dp(12), dp(14), dp(12));
        return tv;
    }

    private String read(String key) {
        try {
            String value = Settings.Global.getString(getContentResolver(), key);
            return value == null || value.isEmpty() ? "未提供" : value;
        } catch (SecurityException restricted) { return "系统限制读取"; }
    }

    @Override protected void onResume() {
        super.onResume();
        String mode = read("private_dns_mode");
        if ("off".equals(mode)) mode = "关闭";
        else if ("opportunistic".equals(mode)) mode = "自动";
        else if ("hostname".equals(mode)) mode = "指定主机";
        dnsValues.setText("模式：" + mode + "\n已配置主机：" + read("private_dns_specifier"));

        String agps = read("assisted_gps_enabled");
        gpsValues.setText("辅助 GPS：" + ("1".equals(agps) ? "开启" : "0".equals(agps) ? "关闭" : agps)
                + "\nSUPL 主机：" + read("assisted_gps_supl_host")
                + "\nSUPL 端口：" + read("assisted_gps_supl_port")
                + "\n时间服务器：" + read("ntp_server"));

        SharedPreferences p = BridgePrefs.prefs(this);
        boolean chatgpt = p.getBoolean("chatgpt", false);
        compatValues.setText(CompatibilityInfo.deviceLine(Build.VERSION.SDK_INT, Build.MODEL)
                + "\n" + CompatibilityInfo.assistantLine(
                        chatgpt,
                        !chatgpt && GoogleSession.selected(this),
                        AppTrust.trusted(this, AppTrust.GOOGLE),
                        AppTrust.trusted(this, AppTrust.GEMINI),
                        AppTrust.trusted(this, "com.openai.chatgpt"))
                + "\n" + CompatibilityInfo.proxyLine(FlClash.compatState(this)));
    }

    private void openSystem(String primary, String fallback) {
        for (String candidate : new String[]{primary, fallback}) {
            Intent pinned = new Intent(candidate).setPackage("com.android.settings");
            if (pinned.resolveActivity(getPackageManager()) != null) {
                UiGuards.openSettings(this, pinned, "请手动进入系统设置");
                return;
            }
        }
        for (String candidate : new String[]{primary, fallback}) {
            Intent generic = new Intent(candidate);
            if (generic.resolveActivity(getPackageManager()) != null) {
                UiGuards.openSettings(this, generic, "请手动进入系统设置");
                return;
            }
        }
        UiGuards.openSettings(this, new Intent(fallback), "请手动进入系统设置");
    }
}
