package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

/** Dedicated tools hub replacing the former HomeActivity AlertDialog text menu. */
public final class ToolsActivity extends ThemedActivity {
    private SharedPreferences badgePrefs;
    private LinearLayout sysCardSlot;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        badgePrefs = getSharedPreferences("badges", MODE_PRIVATE);

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        panel.addView(UiWidgets.pageHeader(this, tokens, "工具", null, false, false));

        panel.addView(UiWidgets.sectionTitle(this, tokens, "AI 快捷直达"));
        boolean stack = UiWidgets.compact(this);
        LinearLayout quick = new LinearLayout(this);
        quick.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout gemini = quickTile(UiIcons.Kind.SPARK, "打开 Gemini", "已校验官方应用", () -> assistant(false));
        LinearLayout chatgpt = quickTile(UiIcons.Kind.CHAT, "打开 ChatGPT", "手动发起语音", () -> assistant(true));
        if (stack) {
            quick.addView(gemini);
            UiWidgets.addGap(this, quick, 10);
            quick.addView(chatgpt);
        } else {
            LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpL.rightMargin = dp(5);
            LinearLayout.LayoutParams lpR = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpR.leftMargin = dp(5);
            quick.addView(gemini, lpL);
            quick.addView(chatgpt, lpR);
        }
        panel.addView(quick);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "系统辅助"));
        sysCardSlot = new LinearLayout(this);
        sysCardSlot.setOrientation(LinearLayout.VERTICAL);
        panel.addView(sysCardSlot);

        setContentView(UiWidgets.wrapScroll(this, panel, false));
        refreshTools();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshTools();
    }

    private LinearLayout quickTile(UiIcons.Kind icon, String title, String desc, Runnable action) {
        LinearLayout tile = UiWidgets.card(this, tokens);
        tile.setPadding(dp(14), dp(14), dp(14), dp(14));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setBackground(UiWidgets.ripple(this, tokens.surface, tokens.divider, UiTokens.CARD_RADIUS, tokens.ripple));
        tile.setFilterTouchesWhenObscured(true);
        tile.setOnClickListener(v -> action.run());

        FrameLayout badge = UiWidgets.iconBadge(this, tokens, icon, true);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(36), dp(36));
        ilp.bottomMargin = dp(10);
        tile.addView(badge, ilp);

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(15.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", 0));
        tv.setTextColor(colors.ink);
        tile.addView(tv);

        TextView dv = new TextView(this);
        dv.setText(desc);
        dv.setTextSize(12.5f);
        dv.setTextColor(colors.muted);
        dv.setPadding(0, dp(2), 0, 0);
        tile.addView(dv);
        return tile;
    }

    private void refreshTools() {
        if (sysCardSlot == null || isFinishing() || isDestroyed()) return;
        sysCardSlot.removeAllViews();
        boolean badgeOn = badgePrefs.getBoolean("enabled", false);

        LinearLayout card = UiWidgets.card(this, tokens);
        card.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.BATTERY,
                "充电监控与常亮", "实时电量、温度、电压与页内常亮", null, true,
                () -> startActivity(new Intent(this, BatteryPanel.class))));
        card.addView(UiWidgets.divider(this, tokens));
        card.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.BELL,
                "通知与桌面角标", "仅统计指定应用活动通知数量", badgeOn ? "已开启" : "已停止", true,
                () -> startActivity(new Intent(this, BadgePanel.class))));
        card.addView(UiWidgets.divider(this, tokens));
        card.addView(UiWidgets.actionRow(this, tokens, UiIcons.Kind.GLOBE,
                "私人 DNS 与辅助定位", "只读查看配置与环境兼容摘要", null, true,
                () -> startActivity(new Intent(this, SystemPanel.class))));
        sysCardSlot.addView(card);
    }

    private void assistant(boolean chat) {
        startActivity(new Intent(this, AssistantShortcut.class).setAction(Intent.ACTION_MAIN).putExtra("chat", chat));
    }
}
