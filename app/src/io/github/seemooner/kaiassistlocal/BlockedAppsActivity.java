package io.github.seemooner.kaiassistlocal;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Isolated privacy-protected screen for editing excluded app package names. */
public final class BlockedAppsActivity extends ThemedActivity {
    private SharedPreferences state;
    private EditText editor;
    private TextView countText;
    private boolean bindingText, dirty;

    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (p, key) -> runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed() && !dirty && "blocked".equals(key)) loadFromPrefs();
            });

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setTitle("应用排除名单");
        state = BridgePrefs.prefs(this);

        LinearLayout panel = UiWidgets.rootPanel(this, tokens);
        panel.addView(UiWidgets.pageHeader(this, tokens, "应用排除名单", "防截屏", false, false));
        panel.addView(UiWidgets.infoBox(this, tokens,
                "每行填写一个完整应用包名（区分大小写）。命中名单或无法确认来源时，将暂停自动唤起、自动收音与长按搜索条。将 Google 加入名单会停用所有画圈入口；无障碍已连接时，磁贴与双击电源发射前也会核验前台排除名单，未连接时自动要求单次确认。本页面已开启防截屏保护。"));
        UiWidgets.addGap(this, panel, UiTokens.GAP);

        LinearLayout card = UiWidgets.card(this, tokens);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(14), dp(14), dp(14));

        countText = new TextView(this);
        countText.setTextSize(13.5f);
        countText.setTextColor(colors.muted);
        body.addView(countText);
        UiWidgets.addGap(this, body, 8);

        editor = new EditText(this);
        editor.setId(android.R.id.edit);
        editor.setSaveEnabled(false);
        editor.setHint("com.example.app");
        editor.setMinLines(5);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setTextSize(14.5f);
        editor.setTextColor(colors.ink);
        editor.setHintTextColor(colors.muted);
        editor.setPadding(dp(12), dp(10), dp(12), dp(10));
        editor.setBackground(UiWidgets.rounded(this, tokens.surfaceSoft, tokens.divider, 12));
        editor.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_VARIATION_URI);
        editor.setFilterTouchesWhenObscured(true);
        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (!bindingText) dirty = true;
            }
        });
        body.addView(editor);
        UiWidgets.addGap(this, body, 12);

        body.addView(UiWidgets.primaryButton(this, tokens, "保存排除名单", this::saveList));
        UiWidgets.addGap(this, body, 8);
        body.addView(UiWidgets.secondaryButton(this, tokens, "清空名单", this::confirmClear));

        card.addView(body);
        panel.addView(card);

        setContentView(UiWidgets.wrapScroll(this, panel, true));
        if (saved != null && saved.getBoolean("dirty", false)) {
            bindingText = true;
            try {
                editor.setText(saved.getString("draft", ""));
                countText.setText("当前已排除 " + BridgePrefs.readBlocked(state).size() + " 个应用（有未保存修改）");
                dirty = true;
            } finally {
                bindingText = false;
            }
        } else {
            loadFromPrefs();
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("dirty", dirty);
        if (dirty && editor != null) out.putString("draft", editor.getText().toString());
    }

    @Override protected void onStart() {
        super.onStart();
        state.registerOnSharedPreferenceChangeListener(prefsListener);
        if (!dirty) loadFromPrefs();
    }

    @Override protected void onStop() {
        state.unregisterOnSharedPreferenceChangeListener(prefsListener);
        super.onStop();
    }

    private void loadFromPrefs() {
        Set<String> names = BridgePrefs.readBlocked(state);
        bindingText = true;
        try {
            editor.setText(String.join("\n", names));
            editor.setError(null);
            countText.setText("当前已排除 " + names.size() + " 个应用");
            dirty = false;
        } finally {
            bindingText = false;
        }
    }

    private void saveList() {
        Set<String> names = new TreeSet<>();
        int line = 0;
        for (String raw : editor.getText().toString().split("\n")) {
            line++;
            String name = raw.trim();
            if (name.isEmpty()) continue;
            if (!BlockedApps.valid(name)) {
                editor.setError("第 " + line + " 行包名无效，未保存");
                return;
            }
            names.add(name);
        }
        BridgePrefs.writeBlocked(state, names);
        dirty = false;
        loadFromPrefs();
        Toast.makeText(this, "已保存 " + names.size() + " 个包名", Toast.LENGTH_SHORT).show();
    }

    private void confirmClear() {
        UiGuards.protect(new AlertDialog.Builder(this)
                .setTitle("清空应用排除名单？")
                .setMessage("清空后将不再排除任何应用。确认清空？")
                .setNegativeButton("取消", null)
                .setPositiveButton("清空", (d, w) -> {
                    BridgePrefs.writeBlocked(state, Collections.emptySet());
                    dirty = false;
                    loadFromPrefs();
                    Toast.makeText(this, "已清空排除名单", Toast.LENGTH_SHORT).show();
                }).show(), true);
    }
}
