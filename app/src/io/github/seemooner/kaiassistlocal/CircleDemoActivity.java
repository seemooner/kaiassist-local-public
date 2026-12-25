package io.github.seemooner.kaiassistlocal;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

/** Non-personal sample page for Circle-to-Search testing. MUST NOT set FLAG_SECURE. */
public final class CircleDemoActivity extends ThemedActivity {
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setTitle("画圈示例页");

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        panel.addView(UiWidgets.pageHeader(this, tokens, "画圈示例页", "无隐私", true, false));
        panel.addView(UiWidgets.infoBox(this, tokens,
                "此页面仅包含几何图形与通用示例文字，不含任何个人配置或账号信息，可用于安全测试画圈搜索。"));
        UiWidgets.addGap(this, panel, UiTokens.GAP);

        LinearLayout card = UiWidgets.card(this, tokens);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(18), dp(16), dp(18));

        TextView headline = new TextView(this);
        headline.setText("示例图形与文字");
        headline.setTextSize(19);
        headline.setTypeface(Typeface.create("sans-serif-medium", 0));
        headline.setTextColor(colors.ink);
        body.addView(headline);

        TextView sample = new TextView(this);
        sample.setText("春风拂柳绿，静水映青山。可以在下方色块区域长按搜索条，测试单次画圈效果。");
        sample.setTextSize(15);
        sample.setTextColor(colors.muted);
        sample.setLineSpacing(dp(3), 1f);
        sample.setPadding(0, dp(8), 0, dp(16));
        body.addView(sample);

        LinearLayout shapes = new LinearLayout(this);
        shapes.setOrientation(LinearLayout.HORIZONTAL);
        shapes.setGravity(Gravity.CENTER_VERTICAL);
        shapes.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

        View block1 = new View(this);
        block1.setBackground(UiWidgets.rounded(this, colors.accent, 0, 14));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(84), 1f);
        lp1.rightMargin = dp(10);
        shapes.addView(block1, lp1);

        View circle = new View(this);
        circle.setBackground(UiWidgets.rounded(this, tokens.warnBorder, 0, 99));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(dp(84), dp(84));
        lp2.rightMargin = dp(10);
        shapes.addView(circle, lp2);

        LinearLayout steps = new LinearLayout(this);
        steps.setOrientation(LinearLayout.VERTICAL);
        steps.setGravity(Gravity.CENTER_VERTICAL);
        int[] widths = {54, 38, 64};
        int[] colorsList = {tokens.okInk, tokens.barDim, colors.accent};
        for (int i = 0; i < widths.length; i++) {
            View bar = new View(this);
            bar.setBackground(UiWidgets.rounded(this, colorsList[i], 0, 6));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(widths[i]), dp(14));
            if (i > 0) blp.topMargin = dp(10);
            steps.addView(bar, blp);
        }
        shapes.addView(steps, new LinearLayout.LayoutParams(0, dp(84), 1f));
        body.addView(shapes);

        card.addView(body);
        panel.addView(card);
        UiWidgets.addGap(this, panel, 16);
        panel.addView(UiWidgets.secondaryButton(this, tokens, "返回", this::finish));

        setContentView(UiWidgets.wrapScroll(this, panel, false));
    }
}
