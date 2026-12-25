package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;

/** Reusable native-View UI components aligned with UiTokens and OriginOS grouped settings style. */
final class UiWidgets {
    private UiWidgets() {}

    static int dp(Context c, int value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    static boolean compact(Context c) {
        Configuration cfg = c.getResources().getConfiguration();
        return cfg.fontScale >= 1.3f || cfg.smallestScreenWidthDp <= 340;
    }

    static GradientDrawable rounded(Context c, int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(c, radiusDp));
        d.setColor(fill);
        if (stroke != 0) d.setStroke(Math.max(1, dp(c, 1)), stroke);
        return d;
    }

    static RippleDrawable ripple(Context c, int fill, int stroke, int radiusDp, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), rounded(c, fill, stroke, radiusDp), null);
    }

    static LinearLayout rootPanel(Context c, UiTokens t) {
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(c, UiTokens.PAD), dp(c, 12), dp(c, UiTokens.PAD), dp(c, 28));
        return panel;
    }

    static ScrollView wrapScroll(Context c, View child, boolean filterObscured) {
        ScrollView scroll = new ScrollView(c);
        scroll.setId(android.R.id.list);
        scroll.setFillViewport(false);
        if (filterObscured) scroll.setFilterTouchesWhenObscured(true);
        int sw = c.getResources().getConfiguration().screenWidthDp;
        if (UiTokens.constrainWidth(sw)) {
            scroll.addView(child, new FrameLayout.LayoutParams(
                    dp(c, UiTokens.MAX_CONTENT_DP), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        } else {
            scroll.addView(child);
        }
        return scroll;
    }

    static void setSwitchEnabled(Switch sw, boolean enabled) {
        sw.setEnabled(enabled);
        sw.setAlpha(enabled ? 1f : 0.45f);
    }

    static void addGap(Context c, LinearLayout parent, int heightDp) {
        View space = new View(c);
        parent.addView(space, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, heightDp)));
    }

    static TextView sectionTitle(Context c, UiTokens t, String label) {
        TextView title = new TextView(c);
        title.setText(label);
        title.setTextSize(13);
        title.setTypeface(Typeface.create("sans-serif-medium", 0));
        title.setTextColor(t.base.accent);
        title.setAccessibilityHeading(true);
        title.setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 6));
        return title;
    }

    static LinearLayout card(Context c, UiTokens t) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(rounded(c, t.surface, t.divider, UiTokens.CARD_RADIUS));
        box.setClipToOutline(true);
        return box;
    }

    static View divider(Context c, UiTokens t) {
        View line = new View(c);
        line.setBackgroundColor(t.divider);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1)));
        lp.setMargins(dp(c, 14), 0, dp(c, 14), 0);
        line.setLayoutParams(lp);
        return line;
    }

    /** Static 3-bar status motif (zero animation; never implies live audio recording). */
    static LinearLayout staticBars(Context c, int color, boolean err) {
        LinearLayout bars = new LinearLayout(c);
        bars.setOrientation(LinearLayout.HORIZONTAL);
        bars.setGravity(Gravity.CENTER_VERTICAL);
        bars.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        int[] heights = err ? new int[]{8, 18, 6} : new int[]{8, 18, 11};
        for (int i = 0; i < heights.length; i++) {
            View bar = new View(c);
            bar.setBackground(rounded(c, color, 0, 2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 3), dp(c, heights[i]));
            if (i > 0) lp.leftMargin = dp(c, 3);
            bars.addView(bar, lp);
        }
        return bars;
    }

    static LinearLayout statusCard(Context c, UiTokens t, SetupStepper.Tone tone,
                                   String line1, String line2, String line3,
                                   String ctaLabel, Runnable ctaAction) {
        int bg = tone == SetupStepper.Tone.READY ? t.okBg : tone == SetupStepper.Tone.ERROR ? t.errBg : t.surface;
        int stroke = tone == SetupStepper.Tone.READY ? t.okBorder : tone == SetupStepper.Tone.ERROR ? t.errBorder : t.divider;
        int ink = tone == SetupStepper.Tone.READY ? t.okInk : tone == SetupStepper.Tone.ERROR ? t.errInk : t.base.ink;
        int barColor = tone == SetupStepper.Tone.READY ? t.barLive : tone == SetupStepper.Tone.ERROR ? t.errInk : t.barDim;

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));
        box.setBackground(rounded(c, bg, stroke, UiTokens.CARD_RADIUS));

        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.TOP);
        LinearLayout bars = staticBars(c, barColor, tone == SetupStepper.Tone.ERROR);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(c, 22));
        barLp.topMargin = dp(c, 2);
        barLp.rightMargin = dp(c, 12);
        top.addView(bars, barLp);

        LinearLayout lines = new LinearLayout(c);
        lines.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = new TextView(c);
        t1.setText(line1);
        t1.setTextSize(16);
        t1.setTypeface(Typeface.create("sans-serif-medium", 0));
        t1.setTextColor(ink);
        t1.setLineSpacing(dp(c, 2), 1f);
        lines.addView(t1);

        if (line2 != null && !line2.isEmpty()) {
            TextView t2 = new TextView(c);
            t2.setText(line2);
            t2.setTextSize(13.5f);
            t2.setTextColor(t.base.muted);
            t2.setLineSpacing(dp(c, 2), 1f);
            t2.setPadding(0, dp(c, 4), 0, 0);
            lines.addView(t2);
        }
        if (line3 != null && !line3.isEmpty()) {
            TextView t3 = new TextView(c);
            t3.setText(line3);
            t3.setTextSize(13.5f);
            t3.setTextColor(t.base.muted);
            t3.setLineSpacing(dp(c, 2), 1f);
            t3.setPadding(0, dp(c, 4), 0, 0);
            lines.addView(t3);
        }
        top.addView(lines, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(top);

        if (ctaLabel != null && ctaAction != null) {
            Button cta = primaryButton(c, t, ctaLabel, ctaAction);
            LinearLayout.LayoutParams ctaLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ctaLp.topMargin = dp(c, 12);
            box.addView(cta, ctaLp);
        }
        return box;
    }

    static Button primaryButton(Context c, UiTokens t, String label, Runnable action) {
        Button b = new Button(c);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(15);
        b.setTypeface(Typeface.create("sans-serif-medium", 0));
        b.setTextColor(t.base.onAccent);
        b.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));
        b.setMinHeight(dp(c, UiTokens.MIN_TOUCH_DP));
        b.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        b.setBackground(ripple(c, t.base.accent, 0, UiTokens.BTN_RADIUS, t.base.dark ? 0x33000000 : 0x33ffffff));
        b.setFilterTouchesWhenObscured(true);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    static Button secondaryButton(Context c, UiTokens t, String label, Runnable action) {
        Button b = new Button(c);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(14.5f);
        b.setTextColor(t.base.ink);
        b.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));
        b.setMinHeight(dp(c, UiTokens.MIN_TOUCH_DP));
        b.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        b.setBackground(ripple(c, t.surfaceSoft, t.divider, UiTokens.BTN_RADIUS, t.ripple));
        b.setFilterTouchesWhenObscured(true);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    static LinearLayout actionRow(Context c, UiTokens t, UiIcons.Kind icon, String title,
                                  String desc, String trailing, boolean chevron, Runnable action) {
        boolean stack = compact(c) && trailing != null && !trailing.isEmpty();
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(c, UiTokens.MIN_ROW_DP));
        row.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        if (action != null) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setBackground(ripple(c, 0x00000000, 0, 0, t.ripple));
            row.setFilterTouchesWhenObscured(true);
            row.setOnClickListener(v -> action.run());
        }

        if (icon != null) {
            FrameLayout badge = iconBadge(c, t, icon, true);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(c, 36), dp(c, 36));
            ilp.rightMargin = dp(c, 12);
            row.addView(badge, ilp);
        }

        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView tv = new TextView(c);
        tv.setText(title);
        tv.setTextSize(15.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", 0));
        tv.setTextColor(t.base.ink);
        body.addView(tv);
        if (desc != null && !desc.isEmpty()) {
            TextView dv = new TextView(c);
            dv.setText(desc);
            dv.setTextSize(13);
            dv.setTextColor(t.base.muted);
            dv.setLineSpacing(dp(c, 2), 1f);
            dv.setPadding(0, dp(c, 2), 0, 0);
            body.addView(dv);
        }
        if (stack) {
            TextView sv = new TextView(c);
            sv.setText(trailing);
            sv.setTextSize(13);
            sv.setTextColor(t.base.accent);
            sv.setPadding(0, dp(c, 4), 0, 0);
            body.addView(sv);
        }
        row.addView(body, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!stack && trailing != null && !trailing.isEmpty()) {
            TextView end = new TextView(c);
            end.setText(trailing);
            end.setTextSize(13);
            end.setTextColor(t.base.muted);
            end.setPadding(dp(c, 8), 0, chevron ? dp(c, 4) : 0, 0);
            row.addView(end);
        }
        if (chevron) {
            ImageView ch = new ImageView(c);
            ch.setImageDrawable(UiIcons.create(UiIcons.Kind.CHEVRON, t.base.muted, dp(c, 18)));
            ch.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(ch, new LinearLayout.LayoutParams(dp(c, 18), dp(c, 18)));
        }
        return row;
    }

    /** Switch row keeping >= 48dp target, obscured-touch filtering, and single-tap toggle UX. */
    static Switch switchRow(Context c, UiTokens t, LinearLayout parent, String title, String desc,
                            boolean filterObscured, CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(c, UiTokens.MIN_ROW_DP));
        row.setPadding(dp(c, 14), dp(c, 10), dp(c, 10), dp(c, 10));
        row.setBackground(ripple(c, 0x00000000, 0, 0, t.ripple));

        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView tv = new TextView(c);
        tv.setText(title);
        tv.setTextSize(15.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", 0));
        tv.setTextColor(t.base.ink);
        body.addView(tv);
        if (desc != null && !desc.isEmpty()) {
            TextView dv = new TextView(c);
            dv.setText(desc);
            dv.setTextSize(12.5f);
            dv.setTextColor(t.base.muted);
            dv.setLineSpacing(dp(c, 2), 1f);
            dv.setPadding(0, dp(c, 2), 0, 0);
            body.addView(dv);
        }
        row.addView(body, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(c);
        sw.setMinWidth(dp(c, UiTokens.MIN_TOUCH_DP));
        sw.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));
        sw.setContentDescription(title);
        sw.setFilterTouchesWhenObscured(filterObscured);
        sw.setOnCheckedChangeListener(listener);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = dp(c, 8);
        row.addView(sw, slp);

        row.setFilterTouchesWhenObscured(filterObscured);
        row.setOnClickListener(v -> {
            if (sw.isEnabled()) sw.toggle();
        });
        parent.addView(row);
        return sw;
    }

    interface IndexListener { void onSelect(int index); }

    static FrameLayout iconBadge(Context c, UiTokens t, UiIcons.Kind kind, boolean accentTint) {
        FrameLayout box = new FrameLayout(c);
        int bg = accentTint ? t.okBg : t.surfaceSoft;
        int stroke = accentTint ? t.okBorder : t.divider;
        int fg = accentTint ? t.base.accent : t.base.muted;
        box.setBackground(rounded(c, bg, stroke, 10));
        box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(UiIcons.create(kind, fg, dp(c, 20)));
        box.addView(iv, new FrameLayout.LayoutParams(dp(c, 20), dp(c, 20), Gravity.CENTER));
        return box;
    }

    static LinearLayout pageHeader(Activity a, UiTokens t, String title,
                                   String badgeText, boolean badgeOk, boolean badgeWarn) {
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, dp(a, 2), 0, dp(a, 12));

        FrameLayout back = new FrameLayout(a);
        back.setBackground(ripple(a, t.surface, t.divider, 12, t.ripple));
        back.setContentDescription("返回");
        back.setClickable(true);
        back.setFocusable(true);
        back.setMinimumWidth(dp(a, UiTokens.MIN_TOUCH_DP));
        back.setMinimumHeight(dp(a, UiTokens.MIN_TOUCH_DP));
        back.setFilterTouchesWhenObscured(true);
        back.setOnClickListener(v -> a.finish());
        ImageView arrow = new ImageView(a);
        arrow.setImageDrawable(UiIcons.create(UiIcons.Kind.BACK, t.base.ink, dp(a, 20)));
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        back.addView(arrow, new FrameLayout.LayoutParams(dp(a, 20), dp(a, 20), Gravity.CENTER));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                dp(a, UiTokens.MIN_TOUCH_DP), dp(a, UiTokens.MIN_TOUCH_DP));
        blp.rightMargin = dp(a, 12);
        bar.addView(back, blp);

        TextView tv = new TextView(a);
        tv.setText(title);
        tv.setTextSize(20);
        tv.setTypeface(Typeface.create("sans-serif-medium", 0));
        tv.setTextColor(t.base.ink);
        tv.setAccessibilityHeading(true);
        tv.setLineSpacing(dp(a, 1), 1f);
        bar.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (badgeText != null && !badgeText.isEmpty()) {
            TextView tag = badge(a, t, badgeText, badgeOk, badgeWarn);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.leftMargin = dp(a, 8);
            bar.addView(tag, tlp);
        }
        return bar;
    }

    static LinearLayout kvRow(Context c, UiTokens t, String key, String value,
                              String pillText, boolean pillOk, boolean pillWarn) {
        boolean stack = compact(c);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        row.setGravity(stack ? Gravity.START : Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(c, 46));
        row.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));

        TextView kv = new TextView(c);
        kv.setText(key);
        kv.setTextSize(13.5f);
        kv.setTextColor(t.base.muted);
        if (stack) {
            row.addView(kv);
        } else {
            LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            klp.rightMargin = dp(c, 10);
            row.addView(kv, klp);
        }

        if (pillText != null && !pillText.isEmpty()) {
            TextView pill = badge(c, t, pillText, pillOk, pillWarn);
            if (stack) {
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                plp.topMargin = dp(c, 4);
                row.addView(pill, plp);
            } else {
                row.addView(pill);
            }
        } else {
            TextView vv = new TextView(c);
            vv.setText(value == null ? "" : value);
            vv.setTextSize(13.5f);
            vv.setTypeface(Typeface.create("sans-serif-medium", 0));
            vv.setTextColor(t.base.ink);
            if (stack) {
                vv.setPadding(0, dp(c, 3), 0, 0);
                row.addView(vv);
            } else {
                vv.setGravity(Gravity.END);
                row.addView(vv);
            }
        }
        return row;
    }

    static LinearLayout metricTile(Context c, UiTokens t, String label, String value) {
        LinearLayout tile = new LinearLayout(c);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));
        tile.setBackground(rounded(c, t.surface, t.divider, UiTokens.CARD_RADIUS));

        TextView vv = new TextView(c);
        vv.setText(value);
        vv.setTextSize(20);
        vv.setTypeface(Typeface.create("sans-serif-medium", 0));
        vv.setTextColor(t.base.ink);
        tile.addView(vv);

        TextView lv = new TextView(c);
        lv.setText(label);
        lv.setTextSize(12.5f);
        lv.setTextColor(t.base.muted);
        lv.setPadding(0, dp(c, 4), 0, 0);
        tile.addView(lv);
        return tile;
    }

    static LinearLayout statusPillRow(Context c, UiTokens t, String title, String subtitle,
                                      String pillText, boolean ok, boolean warn) {
        boolean stack = compact(c);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        row.setGravity(stack ? Gravity.START : Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(c, UiTokens.MIN_ROW_DP));
        row.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));

        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView tv = new TextView(c);
        tv.setText(title);
        tv.setTextSize(15);
        tv.setTypeface(Typeface.create("sans-serif-medium", 0));
        tv.setTextColor(t.base.ink);
        body.addView(tv);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sv = new TextView(c);
            sv.setText(subtitle);
            sv.setTextSize(12.5f);
            sv.setTextColor(t.base.muted);
            sv.setLineSpacing(dp(c, 2), 1f);
            sv.setPadding(0, dp(c, 3), 0, 0);
            body.addView(sv);
        }
        if (stack) {
            row.addView(body);
            TextView pill = badge(c, t, pillText, ok, warn);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = dp(c, 6);
            row.addView(pill, plp);
        } else {
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            blp.rightMargin = dp(c, 10);
            row.addView(body, blp);
            row.addView(badge(c, t, pillText, ok, warn));
        }
        return row;
    }

    static LinearLayout segmentedControl(Context c, UiTokens t, String[] labels,
                                         int selectedIndex, IndexListener onSelect) {
        boolean vertical = compact(c) && c.getResources().getConfiguration().fontScale >= 1.5f;
        LinearLayout track = new LinearLayout(c);
        track.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        track.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        track.setBackground(rounded(c, t.surfaceSoft, t.divider, 14));
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean active = i == selectedIndex;
            Button btn = new Button(c);
            btn.setAllCaps(false);
            btn.setText(labels[i]);
            btn.setTextSize(13.5f);
            btn.setTypeface(active ? Typeface.create("sans-serif-medium", 0) : Typeface.DEFAULT);
            btn.setTextColor(active ? t.okInk : t.base.ink);
            btn.setMinimumHeight(dp(c, UiTokens.MIN_TOUCH_DP));
            btn.setMinHeight(dp(c, UiTokens.MIN_TOUCH_DP));
            btn.setPadding(dp(c, 8), dp(c, 6), dp(c, 8), dp(c, 6));
            btn.setBackground(ripple(c,
                    active ? t.okBg : 0x00000000,
                    active ? t.base.accent : 0,
                    10, t.ripple));
            btn.setSelected(active);
            btn.setContentDescription(labels[i]);
            btn.setFilterTouchesWhenObscured(true);
            btn.setOnClickListener(v -> onSelect.onSelect(idx));
            LinearLayout.LayoutParams lp = vertical
                    ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                if (vertical) lp.topMargin = dp(c, 4);
                else lp.leftMargin = dp(c, 4);
            }
            track.addView(btn, lp);
        }
        return track;
    }

    static TextView badge(Context c, UiTokens t, String text, boolean ok, boolean warn) {
        TextView tag = new TextView(c);
        tag.setText(text);
        tag.setTextSize(11.5f);
        tag.setTypeface(Typeface.create("sans-serif-medium", 0));
        int bg = ok ? t.okBg : warn ? t.warnBg : t.surfaceSoft;
        int fg = ok ? t.okInk : warn ? t.warnInk : t.base.muted;
        int stroke = ok ? t.okBorder : warn ? t.warnBorder : t.divider;
        tag.setTextColor(fg);
        tag.setPadding(dp(c, 8), dp(c, 2), dp(c, 8), dp(c, 2));
        tag.setBackground(rounded(c, bg, stroke, 99));
        return tag;
    }

    static TextView riskBanner(Context c, UiTokens t, String text) {
        TextView box = new TextView(c);
        box.setText(text);
        box.setTextSize(13.5f);
        box.setTextColor(t.warnInk);
        box.setLineSpacing(dp(c, 2), 1f);
        box.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        box.setBackground(rounded(c, t.warnBg, t.warnBorder, 14));
        return box;
    }

    static LinearLayout infoBox(Context c, UiTokens t, String text) {
        LinearLayout box = new LinearLayout(c);
        box.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        box.setBackground(rounded(c, t.surfaceSoft, t.divider, 12));
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTextColor(t.base.muted);
        tv.setLineSpacing(dp(c, 2), 1f);
        box.addView(tv);
        return box;
    }

    /** Pure in-window schematic preview of the pill placement; never creates a system overlay. */
    static final class PillPreview {
        final FrameLayout view;
        private final TextView caption, pill;

        PillPreview(Context c, UiTokens t) {
            view = new FrameLayout(c);
            view.setBackground(rounded(c, t.base.paper, t.divider, 14));
            view.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 122)));

            caption = new TextView(c);
            caption.setTextSize(11.5f);
            caption.setTextColor(t.base.muted);
            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
            clp.setMargins(dp(c, 10), dp(c, 8), dp(c, 10), 0);
            view.addView(caption, clp);

            View navTrack = new View(c);
            navTrack.setBackground(rounded(c, t.barDim, 0, 99));
            FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(dp(c, 92), dp(c, 4),
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            nlp.bottomMargin = dp(c, 8);
            view.addView(navTrack, nlp);

            pill = new TextView(c);
            pill.setText("长按搜索");
            pill.setTextSize(10);
            pill.setTypeface(Typeface.create("sans-serif-medium", 0));
            pill.setTextColor(t.base.onAccent);
            pill.setGravity(Gravity.CENTER);
            pill.setBackground(rounded(c, t.base.accent, 0, 99));
            view.addView(pill, new FrameLayout.LayoutParams(dp(c, 76), dp(c, 20), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        }

        void update(Context c, int side, boolean raised) {
            String sideName = side == 1 ? "靠左" : side == 2 ? "靠右" : "居中";
            caption.setText("位置预览（" + sideName + " · " + (raised ? "上移一档" : "默认高度") + "）· 预览中不会调用 Google");
            int horiz = side == 1 ? Gravity.START : side == 2 ? Gravity.END : Gravity.CENTER_HORIZONTAL;
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(c, 76), dp(c, 20), Gravity.BOTTOM | horiz);
            lp.bottomMargin = dp(c, raised ? 46 : 24);
            if (side == 1) lp.leftMargin = dp(c, 16);
            if (side == 2) lp.rightMargin = dp(c, 16);
            pill.setLayoutParams(lp);
        }
    }
}
