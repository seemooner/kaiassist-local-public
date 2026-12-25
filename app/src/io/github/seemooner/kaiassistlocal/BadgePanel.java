package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class BadgePanel extends ThemedActivity {
    private SharedPreferences prefs;
    private TextView stateText, summaryText;
    private EditText names;
    private boolean bindingText, dirty;

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (isFinishing() || isDestroyed()) return;
            updateStatus();
            stateText.postDelayed(this, 1500);
        }
    };

    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (p, key) -> runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (!dirty && ("packages".equals(key) || "enabled".equals(key))) loadPackages();
                updateStatus();
            });

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setTitle("通知与桌面角标");
        prefs = getSharedPreferences("badges", MODE_PRIVATE);

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        panel.addView(UiWidgets.infoBox(this, tokens,
                "系统通知访问权限覆盖所有通知。本应用只统计当前用户指定应用的活动通知，不读取标题或正文；分组摘要、常驻通知和秘密通知不计入。条数不等于未读消息数。启用后会向 Vivo 系统桌面请求显示数量，旁人可能看到，桌面也可能忽略请求。"));

        panel.addView(UiWidgets.sectionTitle(this, tokens, "运行状态"));
        LinearLayout statusCard = UiWidgets.card(this, tokens);
        stateText = paddedText(13.5f, colors.ink);
        statusCard.addView(stateText);
        statusCard.addView(UiWidgets.divider(this, tokens));
        summaryText = paddedText(13f, colors.muted);
        statusCard.addView(summaryText);
        panel.addView(statusCard);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "统计名单（1–20 个应用）"));
        LinearLayout editCard = UiWidgets.card(this, tokens);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(14), dp(14), dp(14));

        names = new EditText(this);
        names.setId(android.R.id.edit);
        names.setSaveEnabled(false);
        names.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        names.setHint("com.example.chat");
        names.setMinLines(4);
        names.setGravity(Gravity.TOP | Gravity.START);
        names.setTextSize(14.5f);
        names.setTextColor(colors.ink);
        names.setHintTextColor(colors.muted);
        names.setPadding(dp(12), dp(10), dp(12), dp(10));
        names.setBackground(UiWidgets.rounded(this, tokens.base.paper, tokens.divider, 12));
        names.setFilterTouchesWhenObscured(true);
        names.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (!bindingText) dirty = true;
            }
        });
        body.addView(names);
        UiWidgets.addGap(this, body, 12);
        body.addView(UiWidgets.primaryButton(this, tokens, "保存并启用统计", this::enable));
        editCard.addView(body);
        panel.addView(editCard);

        panel.addView(UiWidgets.sectionTitle(this, tokens, "停止与撤权（两步独立）"));
        LinearLayout stopCard = UiWidgets.card(this, tokens);
        stopCard.addView(UiWidgets.actionRow(this, tokens, null,
                "停止统计并清除名单",
                "仅停止应用内统计并尝试将桌面角标清零（无法恢复原数字）；不会撤销系统通知访问权限。",
                null, false, () -> {
                    prefs.edit().remove("packages").putBoolean("enabled", false).apply();
                    dirty = false;
                    loadPackages();
                    updateStatus();
                    Toast.makeText(this, "已停止统计。如需彻底撤权，请在下方打开系统通知访问设置。", Toast.LENGTH_LONG).show();
                }));
        stopCard.addView(UiWidgets.divider(this, tokens));
        stopCard.addView(UiWidgets.actionRow(this, tokens, null,
                "打开系统通知访问设置",
                "在此手动授予或撤销系统级通知使用权",
                null, true, () -> UiGuards.openSettings(
                        this, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                        "请手动查找系统通知访问设置")));
        panel.addView(stopCard);

        setContentView(UiWidgets.wrapScroll(this, panel, true));
        if (saved != null && saved.getBoolean("dirty", false)) {
            bindingText = true;
            try {
                names.setText(saved.getString("draft", ""));
                dirty = true;
            } finally {
                bindingText = false;
            }
        } else {
            loadPackages();
        }
        updateStatus();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("dirty", dirty);
        if (dirty && names != null) out.putString("draft", names.getText().toString());
    }

    @Override protected void onStart() {
        super.onStart();
        prefs.registerOnSharedPreferenceChangeListener(prefsListener);
        if (!dirty) loadPackages();
        updateStatus();
    }

    @Override protected void onStop() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener);
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        refresh.run();
    }

    @Override protected void onPause() {
        if (stateText != null) stateText.removeCallbacks(refresh);
        super.onPause();
    }

    private TextView paddedText(float size, int color) {
        TextView tv = new TextView(this);
        tv.setTextSize(size);
        tv.setTextColor(color);
        tv.setLineSpacing(dp(3), 1f);
        tv.setPadding(dp(14), dp(12), dp(14), dp(12));
        return tv;
    }

    private void loadPackages() {
        Set<String> pkgs = new TreeSet<>(prefs.getStringSet("packages", Collections.emptySet()));
        bindingText = true;
        try {
            names.setText(String.join("\n", pkgs));
            names.setError(null);
            dirty = false;
        } finally {
            bindingText = false;
        }
    }

    private void updateStatus() {
        boolean on = prefs.getBoolean("enabled", false);
        Boolean perm = BadgeListener.isConnected() ? Boolean.TRUE : RecoveryPanel.notificationListenerEnabled(this);
        String permLabel = perm == null ? "未知" : (perm ? "已授权" : "未授权");
        stateText.setText("本地统计开关：" + (on ? "已开启" : "已停止")
                + "\n系统通知授权：" + permLabel
                + "\n监听服务连接：" + (BadgeListener.isConnected() ? "已连接" : "未连接"));
        summaryText.setText(on
                ? BadgeListener.summary(new TreeSet<>(prefs.getStringSet("packages", Collections.emptySet())))
                : "已停止本地统计（停止不会自动撤销系统授权）");
    }

    private void enable() {
        Set<String> chosen = new TreeSet<>();
        for (String line : names.getText().toString().split("\n")) {
            String pkg = line.trim();
            if (pkg.isEmpty()) continue;
            if (!BlockedApps.valid(pkg) || pkg.equals(getPackageName())) {
                names.setError("请填写其他应用的完整包名");
                return;
            }
            chosen.add(pkg);
        }
        if (chosen.isEmpty() || chosen.size() > 20) {
            names.setError("请选择 1 至 20 个应用");
            return;
        }
        prefs.edit().putStringSet("packages", new HashSet<>(chosen)).putBoolean("enabled", true).apply();
        dirty = false;
        loadPackages();
        updateStatus();
    }
}
