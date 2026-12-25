package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowManager;
import android.widget.*;

public final class SystemPanel extends ThemedActivity {
    private LinearLayout dnsSlot, gpsSlot, compatSlot;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        panel.addView(UiWidgets.pageHeader(this, tokens, "私人 DNS 与辅助定位", "只读", false, false));

        panel.addView(UiWidgets.sectionTitle(this, tokens, "私人 DNS"));
        dnsSlot = new LinearLayout(this);
        dnsSlot.setOrientation(LinearLayout.VERTICAL);
        panel.addView(dnsSlot);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "辅助定位（AGPS）"));
        gpsSlot = new LinearLayout(this);
        gpsSlot.setOrientation(LinearLayout.VERTICAL);
        panel.addView(gpsSlot);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "设备与功能兼容摘要"));
        compatSlot = new LinearLayout(this);
        compatSlot.setOrientation(LinearLayout.VERTICAL);
        panel.addView(compatSlot);

        UiWidgets.addGap(this, panel, UiTokens.GAP);
        panel.addView(UiWidgets.infoBox(this, tokens,
                "仅显示系统公开的配置值，不代表服务器可用或设置已生效。本页不读取位置、不测试网络、不写入系统设置。"));

        setContentView(UiWidgets.wrapScroll(this, panel, true));
    }

    private String read(String key) {
        try {
            String value = Settings.Global.getString(getContentResolver(), key);
            return value == null || value.isEmpty() ? "未提供" : value;
        } catch (SecurityException restricted) { return "系统限制读取"; }
    }

    @Override protected void onResume() {
        super.onResume();
        dnsSlot.removeAllViews();
        String mode = read("private_dns_mode");
        String modeLabel = mode;
        boolean dnsOn = false;
        if ("off".equals(mode)) modeLabel = "关闭";
        else if ("opportunistic".equals(mode)) { modeLabel = "自动"; dnsOn = true; }
        else if ("hostname".equals(mode)) { modeLabel = "指定主机"; dnsOn = true; }
        LinearLayout dnsCard = UiWidgets.card(this, tokens);
        dnsCard.addView(UiWidgets.kvRow(this, tokens, "模式", null, modeLabel, dnsOn, false));
        dnsCard.addView(UiWidgets.divider(this, tokens));
        dnsCard.addView(UiWidgets.kvRow(this, tokens, "已配置主机", read("private_dns_specifier"), null, false, false));
        dnsCard.addView(UiWidgets.divider(this, tokens));
        dnsCard.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.GLOBE,
                "打开私人 DNS 设置", "在系统设置中自行查看或修改", null, true,
                () -> openSystem("android.settings.PRIVATE_DNS_SETTINGS", Settings.ACTION_WIRELESS_SETTINGS)));
        dnsSlot.addView(dnsCard);

        gpsSlot.removeAllViews();
        String agps = read("assisted_gps_enabled");
        String agpsLabel = "1".equals(agps) ? "开启" : "0".equals(agps) ? "关闭" : agps;
        LinearLayout gpsCard = UiWidgets.card(this, tokens);
        gpsCard.addView(UiWidgets.kvRow(this, tokens, "辅助 GPS", null, agpsLabel, "1".equals(agps), false));
        gpsCard.addView(UiWidgets.divider(this, tokens));
        gpsCard.addView(UiWidgets.kvRow(this, tokens, "SUPL 主机", read("assisted_gps_supl_host"), null, false, false));
        gpsCard.addView(UiWidgets.divider(this, tokens));
        gpsCard.addView(UiWidgets.kvRow(this, tokens, "SUPL 端口", read("assisted_gps_supl_port"), null, false, false));
        gpsCard.addView(UiWidgets.divider(this, tokens));
        gpsCard.addView(UiWidgets.kvRow(this, tokens, "时间服务器", read("ntp_server"), null, false, false));
        gpsCard.addView(UiWidgets.divider(this, tokens));
        gpsCard.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.SETTINGS,
                "打开定位设置", "在系统设置中自行查看或修改", null, true,
                () -> openSystem(Settings.ACTION_LOCATION_SOURCE_SETTINGS, Settings.ACTION_SETTINGS)));
        gpsSlot.addView(gpsCard);

        compatSlot.removeAllViews();
        SharedPreferences p = BridgePrefs.prefs(this);
        boolean chatgpt = p.getBoolean("chatgpt", false);
        LinearLayout compatCard = UiWidgets.card(this, tokens);
        compatCard.addView(UiWidgets.kvRow(this, tokens, "设备与接口",
                CompatibilityInfo.deviceLine(Build.VERSION.SDK_INT, Build.MODEL), null, false, false));
        compatCard.addView(UiWidgets.divider(this, tokens));
        compatCard.addView(UiWidgets.kvRow(this, tokens, "助手状态",
                CompatibilityInfo.assistantLine(
                        chatgpt,
                        !chatgpt && GoogleSession.selected(this),
                        AppTrust.trusted(this, AppTrust.GOOGLE),
                        AppTrust.trusted(this, AppTrust.GEMINI),
                        AppTrust.trusted(this, "com.openai.chatgpt")), null, false, false));
        compatCard.addView(UiWidgets.divider(this, tokens));
        compatCard.addView(UiWidgets.kvRow(this, tokens, "代理联动",
                CompatibilityInfo.proxyLine(FlClash.compatState(this)), null, false, false));
        compatSlot.addView(compatCard);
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
