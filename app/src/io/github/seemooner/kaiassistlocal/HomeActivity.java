package io.github.seemooner.kaiassistlocal;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

public final class HomeActivity extends ThemedActivity {
    private static final int PHOTO = 12;
    private static final String[] MODES = {"跟随系统","浅色","深色"};
    private LinearLayout panel;
    private TextView status, proxyStatus;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        BootPolicy.apply(this,getSharedPreferences("bridge",MODE_PRIVATE));
        ScrollView scroll = new ScrollView(this);
        scroll.setId(android.R.id.list);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24),dp(24),dp(24),dp(32));
        scroll.addView(panel);
        TextView brand = new TextView(this);
        brand.setText("KaiAssist Local");
        brand.setTextSize(26);
        brand.setTextColor(colors.ink);
        brand.setTypeface(Typeface.create("sans-serif-medium",0));
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setAccessibilityHeading(true);
        android.graphics.drawable.Drawable logo = getApplicationInfo().loadIcon(getPackageManager());
        logo.setBounds(0,0,dp(40),dp(40));
        brand.setCompoundDrawablesRelative(logo,null,null,null);
        brand.setCompoundDrawablePadding(dp(12));
        panel.addView(brand);
        heading(panel,"助手");
        status = note("");
        Button setup = row("小V 桥接与画圈搜索",() -> open(BridgeSettings.class));
        android.graphics.drawable.GradientDrawable fill = new android.graphics.drawable.GradientDrawable();
        fill.setCornerRadius(dp(14));
        fill.setColor(colors.accent);
        setup.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(colors.dark ? 0x33000000 : 0x33ffffff),fill,null));
        setup.setTextColor(colors.onAccent);
        setup.setGravity(Gravity.CENTER);
        row("画圈搜索入口设置",() -> startActivity(new android.content.Intent(this,BridgeSettings.class)
                .putExtra("circleSettings",true)));
        row("运行诊断与恢复",() -> RecoveryPanel.show(this));
        row("打开 Gemini",() -> assistant(false));
        row("打开 ChatGPT",() -> assistant(true));
        heading(panel,"智能工具");
        row("选择一张照片，用 Gemini 修图",this::choosePhoto);
        note("可消除路人、替换背景或自定义指令。确认后才会将原图和指令交给 Gemini，可能由 Google 云端处理。");
        heading(panel,"系统工具");
        row("充电监控与常亮",() -> open(BatteryPanel.class));
        row("通知与桌面角标",() -> open(BadgePanel.class));
        row("私人 DNS 与辅助定位",() -> open(SystemPanel.class));
        heading(panel,"设置");
        proxyStatus = note("");
        row("配置 FlClash",() -> FlClash.show(this,this::refreshProxy));
        row("隐私、权限与错误摘要",() -> open(PrivacyPanel.class));
        if (mode < 0 || mode >= MODES.length) mode = 0;
        row("外观 · " + MODES[mode],() -> new AlertDialog.Builder(this)
                .setTitle("应用外观").setSingleChoiceItems(MODES,mode,(dialog,index) -> {
                    dialog.dismiss();
                    if (index == mode) return;
                    getSharedPreferences("appearance",MODE_PRIVATE).edit().putInt("mode",index).apply();
                    recreate();
                }).setNegativeButton("取消",null).show());
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        Diagnostics.update(this,null);
        status.setText(RecoveryPanel.summary(this));
        refreshProxy();
    }

    private void refreshProxy() {
        proxyStatus.setText(FlClash.summary(this));
    }

    private TextView note(String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(15);
        v.setTextColor(colors.muted);
        v.setLineSpacing(dp(3),1);
        v.setPadding(0,0,0,dp(8));
        panel.addView(v);
        return v;
    }

    private Button row(String label,Runnable action) {
        Button b = new Button(this,null,android.R.attr.borderlessButtonStyle);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(16);
        b.setTextColor(colors.ink);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setMinHeight(dp(52));
        b.setPadding(dp(8),dp(8),dp(8),dp(8));
        b.setOnClickListener(v -> action.run());
        panel.addView(b,-1,-2);
        return b;
    }

    private void open(Class<?> screen) { startActivity(new Intent(this,screen)); }

    private void assistant(boolean chat) {
        startActivity(new Intent(this,AssistantShortcut.class).setAction(Intent.ACTION_MAIN).putExtra("chat",chat));
    }

    private void choosePhoto() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),PHOTO);
        } catch (ActivityNotFoundException | SecurityException e) { failed(); }
    }

    private void failed() {
        Toast.makeText(this,"无法选取图片，请从相册分享一张照片到 KaiAssist Local",0).show();
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request != PHOTO || result != RESULT_OK) return;
        try {
            Uri uri = data == null ? null : data.getData();
            if (uri == null || !"content".equals(uri.getScheme()) || data.getClipData()!=null
                    || (data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION)==0) {
                failed();
                return;
            }
            new Thread(() -> {
                String type;
                try { type = getContentResolver().getType(uri); }
                catch (RuntimeException denied) { type = null; }
                String mime = type;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!ShareInputPolicy.allow(Intent.ACTION_SEND,"content",uri.getEncodedAuthority(),mime,true,1)) {
                        failed();
                        return;
                    }
                    try {
                        Intent edit = new Intent(this,ShareActivity.class).setAction(Intent.ACTION_SEND)
                                .setType(mime).putExtra(Intent.EXTRA_STREAM,uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        edit.setClipData(ClipData.newRawUri("photo",uri));
                        startActivity(edit);
                    } catch (RuntimeException denied) { failed(); }
                });
            },"selected-photo-type").start();
        } catch (RuntimeException malformed) { failed(); }
    }
}
