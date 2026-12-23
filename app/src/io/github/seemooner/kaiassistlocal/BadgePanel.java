package io.github.seemooner.kaiassistlocal;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowManager;
import android.widget.*;
import java.util.*;

public final class BadgePanel extends ThemedActivity {
    private SharedPreferences prefs;
    private TextView status;
    private EditText names;
    private final Runnable refresh = new Runnable() {
        public void run() {
            status.setText(prefs.getBoolean("enabled",false)
                    ? BadgeListener.summary(prefs.getStringSet("packages",Collections.emptySet()))
                    : "已停止本地统计");
            status.postDelayed(this,1500);
        }
    };
    @Override protected void onResume() { super.onResume(); refresh.run(); }
    @Override protected void onPause() { status.removeCallbacks(refresh); super.onPause(); }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setTitle("通知与桌面角标");
        prefs=getSharedPreferences("badges",MODE_PRIVATE);
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*getResources().getDisplayMetrics().density);
        panel.setPadding(pad,pad,pad,pad);
        TextView info=new TextView(this);
        info.setText("系统通知访问权限覆盖所有通知。这里只统计当前用户指定应用的活动通知，不读取标题或正文。分组摘要、常驻通知和秘密通知不计入。条数不等于未读消息数。\n\n输入应用包名，每行一个，最多 20 个。开启后会向 Vivo 系统桌面请求显示数量，旁人可能看到。桌面可能忽略请求。");
        panel.addView(info);
        names=new EditText(this);
        names.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        names.setHint("com.example.chat");
        names.setText(String.join("\n",new TreeSet<>(prefs.getStringSet("packages",Collections.emptySet()))));
        panel.addView(names);
        button(panel,"保存并启用统计",this::enable);
        button(panel,"打开系统通知访问设置",() -> UiGuards.openSettings(
                this,new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),"请手动查找系统通知访问设置"));
        button(panel,"停止统计并清除名单",() -> {
            prefs.edit().clear().putBoolean("enabled",false).apply();
            names.setText("");
            Toast.makeText(this,"已停止。请在系统设置中单独撤销通知访问权限。",1).show();
        });
        status=new TextView(this);
        panel.addView(status);
        ScrollView scroll=new ScrollView(this);
        scroll.setFilterTouchesWhenObscured(true);
        scroll.addView(panel);
        setContentView(scroll);
    }
    private void button(LinearLayout panel,String title,Runnable action) {
        Button b=new Button(this);
        b.setText(title);
        b.setFilterTouchesWhenObscured(true);
        b.setOnClickListener(v->action.run());
        panel.addView(b);
    }
    private void enable() {
        Set<String> chosen=new TreeSet<>();
        for (String line:names.getText().toString().split("\n")) {
            String pkg=line.trim();
            if (pkg.isEmpty()) continue;
            if (!BlockedApps.valid(pkg) || pkg.equals(getPackageName())) {
                names.setError("请填写其他应用的完整包名"); return;
            }
            chosen.add(pkg);
        }
        if (chosen.isEmpty() || chosen.size()>20) { names.setError("请选择 1 至 20 个应用"); return; }
        prefs.edit().putStringSet("packages",chosen).putBoolean("enabled",true).apply();
        names.setText(String.join("\n",chosen));
    }
}
