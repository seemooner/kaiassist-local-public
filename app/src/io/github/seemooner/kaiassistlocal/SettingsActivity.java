package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.*;

/** Dedicated settings hub replacing HomeActivity AlertDialog menus and the raw FlClash popup. */
public final class SettingsActivity extends ThemedActivity {
    private static final String[] MODES = {"跟随系统", "浅色", "深色"};
    private LinearLayout proxySlot;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        panel.addView(UiWidgets.pageHeader(this, tokens, "设置", null, false, false));

        panel.addView(UiWidgets.sectionTitle(this, tokens, "外观"));
        int currentMode = (mode < 0 || mode >= MODES.length) ? 0 : mode;
        panel.addView(UiWidgets.segmentedControl(this, tokens, MODES, currentMode, idx -> {
            if (idx == currentMode) return;
            getSharedPreferences("appearance", MODE_PRIVATE).edit().putInt("mode", idx).apply();
            recreate();
        }));

        panel.addView(UiWidgets.sectionTitle(this, tokens, "智能代理联动 · FlClash"));
        proxySlot = new LinearLayout(this);
        proxySlot.setOrientation(LinearLayout.VERTICAL);
        panel.addView(proxySlot);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "诊断与隐私"));
        LinearLayout diagCard = UiWidgets.card(this, tokens);
        diagCard.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.PULSE,
                "运行诊断与恢复", "查看连接事实、兼容状态与手动排查指引", null, true,
                () -> startActivity(new Intent(this, RecoveryActivity.class))));
        diagCard.addView(UiWidgets.divider(this, tokens));
        diagCard.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.SHIELD,
                "隐私、权限与错误摘要", "三态权限、屏幕分享与本地错误记录", null, true,
                () -> startActivity(new Intent(this, PrivacyPanel.class))));
        panel.addView(diagCard);

        setContentView(UiWidgets.wrapScroll(this, panel, true));
        refreshProxy();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshProxy();
    }

    private void refreshProxy() {
        if (proxySlot == null || isFinishing() || isDestroyed()) return;
        proxySlot.removeAllViews();
        FlClash.buildSection(this, tokens, proxySlot, this::refreshProxy);
    }
}
