package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.*;

public final class BridgeSettings extends ThemedActivity {
    private TextView status;
    private Button retry;

    private void refreshSoon() {
        status.removeCallbacks(refreshStatus);
        status.postDelayed(refreshStatus,1600);
    }
    private final Runnable refreshStatus = () -> {
        if (isDestroyed() || isFinishing()) return;
        retry.setVisibility(BridgeService.configurationFailed ? android.view.View.VISIBLE : android.view.View.GONE);
        status.setText((BridgeService.configurationFailed ? "无障碍配置未完成，桥接已暂停" :
                BridgeService.configuring ? "正在恢复无障碍配置" :
                BridgeService.connected ? "无障碍服务已连接" : "等待系统连接无障碍服务")
                + " · 前台通知" + (BridgeMonitor.running ? "运行中" : "未运行")
                + "\n" + RecoveryPanel.battery(this) + AssistantDispatch.recent());
    };

    @Override protected void onPause() {
        status.removeCallbacks(refreshStatus);
        super.onPause();
    }
    private AccessPanel access;
    @Override protected void onDestroy() {
        if (access != null) access.close();
        super.onDestroy();
    }
    private CheckBox masterBox, micBox, touchBox, pillBox;
    private SharedPreferences state;

    @Override protected void onResume() {
        super.onResume();
        access.refresh();
        masterBox.setChecked(state.getBoolean("on",false));
        micBox.setChecked(state.getBoolean("mic",false) && micBox.isEnabled());
        if (state.getBoolean("vtouch",false) && state.getLong("vtVersion",0) != BridgeService.version(this)) {
            state.edit().remove("vtClass").remove("vtVersion").putBoolean("vtouch",false).apply();
        }
        touchBox.setChecked(state.getBoolean("vtouch",false));
        pillBox.setChecked(state.getBoolean("pill",false));
        refreshStatus.run();
        refreshSoon();
    }

    private void addCalibration(LinearLayout panel, CheckBox circle) {
        TextView explain = new TextView(this);
        explain.setText("智慧识屏 · 实验性\n打开桥接和画圈搜索后，点校准并触发一次智慧识屏，30 秒内返回点确认。只暂存窗口类名。启用后会检查应用窗口包名，并在匹配时自动请求 Google 处理屏幕内容和截图。");
        panel.addView(explain);
        Button learn = new Button(this);
        learn.setText("开始 30 秒校准");
        Button confirm = new Button(this);
        confirm.setText("检查并确认候选窗口");
        touchBox = new CheckBox(this);
        touchBox.setFilterTouchesWhenObscured(true);
        touchBox.setText("智慧识屏自动转画圈搜索");
        touchBox.setOnCheckedChangeListener((v,on) -> {
            if (on && (!masterBox.isChecked() || !circle.isChecked()
                    || state.getLong("vtVersion",0) <= 0
                    || state.getLong("vtVersion",0) != BridgeService.version(this))) {
                v.setChecked(false);
                Toast.makeText(this,"请先打开桥接和画圈搜索，并完成当前版本校准",0).show();
                return;
            }
            state.edit().putBoolean("vtouch",on).apply();
        });
        learn.setOnClickListener(v -> {
            if (!BridgeService.connected || !masterBox.isChecked() || !circle.isChecked()) {
                Toast.makeText(this,"需要无障碍连接、桥接和画圈搜索开关",0).show();
                return;
            }
            touchBox.setChecked(false);
            BridgeService.calibration.begin(android.os.SystemClock.uptimeMillis());
            learn.removeCallbacks(expire);
            learn.postDelayed(expire,30000);
            Toast.makeText(this,"请触发一次智慧识屏，再返回确认",0).show();
        });
        confirm.setOnClickListener(v -> {
            long version = BridgeService.version(this);
            String name = BridgeService.calibration.peek(android.os.SystemClock.uptimeMillis(),version);
            if (name == null) {
                Toast.makeText(this,"没有有效候选，请重新校准",0).show();
                return;
            }
            UiGuards.protect(new android.app.AlertDialog.Builder(this).setTitle("确认这是智慧识屏窗口？")
                    .setMessage(name).setNegativeButton("取消",null)
                    .setPositiveButton("保存",(d,w) -> {
                        if (version != BridgeService.version(this) || !name.equals(BridgeService.calibration.peek(
                                android.os.SystemClock.uptimeMillis(),version))) {
                            Toast.makeText(this,"校准已失效",0).show();
                            return;
                        }
                        state.edit().putString("vtClass",name).putLong("vtVersion",version).apply();
                        BridgeService.calibration.clear();
                        Toast.makeText(this,"已保存，请手动启用",0).show();
                    }).show(),true);
        });
        panel.addView(learn);
        panel.addView(confirm);
        panel.addView(touchBox);
    }

    private static final Runnable expire = () -> BridgeService.calibration.active(android.os.SystemClock.uptimeMillis());
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setTitle("助手与画圈搜索");
        SharedPreferences prefs = getSharedPreferences("bridge", MODE_PRIVATE);
        BootPolicy.apply(this,prefs);
        state = prefs;
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(24 * getResources().getDisplayMetrics().density);
        panel.setPadding(pad,pad,pad,pad);
        TextView help = new TextView(this);
        help.setText("需自行在系统设置授权无障碍。仅在解锁后识别小V助手窗口，默认尝试打开 Google 助手。已启用桥接时可检查交互窗口类型及小V窗口标识。使用 Gemini 时请先在 Google 中选中它。Google 不是默认语音服务时，优先打开已验证的 Gemini 应用，不自动收音。\n\n自动收音会核对可见应用的窗口和包名，检查助手窗口的按钮描述，并在唤起后 3 秒内尝试点击一次麦克风。语音可能交由 Google 云端处理。");
        status = new TextView(this);
        panel.addView(status);
        retry = new Button(this);
        retry.setText("重试桥接配置");
        retry.setFilterTouchesWhenObscured(true);
        retry.setOnClickListener(v -> {
            BridgeService.retryConfiguration();
            refreshStatus.run();
            refreshSoon();
        });
        panel.addView(retry);
        if (OverlayPolicy.supported(android.os.Build.VERSION.SDK_INT,android.os.Build.MODEL,false)) {
            Button test = new Button(this);
            test.setText("测试 Google 助手悬窗（可能启用语音）");
            test.setFilterTouchesWhenObscured(true);
            test.setOnClickListener(v -> {
                if (prefs.getStringSet("blocked",java.util.Collections.emptySet()).contains(AppTrust.GOOGLE)) {
                    Toast.makeText(this,"Google 已在排除名单中",0).show();
                    return;
                }
                VoiceOverlay36.Result result = BridgeService.requestOverlay(this);
                status.removeCallbacks(refreshStatus);
                status.setText("本次会话请求 · "+result.name()+"（以实际显示为准）");
            });
            panel.addView(test);
        }
        Button health = new Button(this);
        health.setText("运行诊断与恢复");
        health.setOnClickListener(v -> RecoveryPanel.show(this));
        panel.addView(health);
        panel.addView(help);
        heading(panel,"唤醒与收音");
        CheckBox master = new CheckBox(this);
        master.setText("启用小V桥接");
        master.setChecked(prefs.getBoolean("on", false));
        CheckBox chat = new CheckBox(this);
        chat.setText("改为打开 ChatGPT 官方应用（手动开始语音）");
        chat.setChecked(prefs.getBoolean("chatgpt", false));
        CheckBox mic = new CheckBox(this);
        mic.setText("可选 · 在 Gemini 悬窗中尝试点击一次麦克风（默认关闭）");
        mic.setEnabled(master.isChecked() && !chat.isChecked());
        mic.setFilterTouchesWhenObscured(true);
        mic.setChecked(mic.isEnabled() && prefs.getBoolean("mic", false));
        masterBox = master;
        micBox = mic;
        master.setOnCheckedChangeListener((v,on) -> {
            prefs.edit().putBoolean("on", on).apply();
            refreshSoon();
            mic.setEnabled(on && !chat.isChecked());
            if (!on) { mic.setChecked(false); touchBox.setChecked(false); pillBox.setChecked(false); }
        });
        mic.setOnCheckedChangeListener((v,on) -> prefs.edit().putBoolean("mic", on).apply());
        panel.addView(master);
        Button probe = new Button(this);
        probe.setText("小V 唤醒诊断（仅内存，2 分钟）");
        probe.setOnClickListener(v -> {
            if (BridgeService.trace.active(android.os.SystemClock.elapsedRealtime())) {
                BridgeService.clearTrace();
                Toast.makeText(this,"诊断已停止并清空",0).show();
            } else if (BridgeService.connected && master.isChecked()) {
                BridgeService.beginTrace();
                Toast.makeText(this,"仅记录小V窗口类名、事件类型、延迟分组和处理阶段。再次点击清空。",1).show();
            } else Toast.makeText(this,"请先连接并开启桥接",0).show();
        });
        panel.addView(probe);
        CheckBox resume = new CheckBox(this);
        resume.setText("重启后沿用桥接和自动操作开关（依赖系统重连无障碍）");
        resume.setChecked(prefs.getBoolean("resume",false));
        resume.setOnCheckedChangeListener((v,on) -> prefs.edit().putBoolean("resume",on).apply());
        panel.addView(resume);
        Button battery = new Button(this);
        battery.setText("查看系统电池优化设置");
        battery.setOnClickListener(v -> UiGuards.openSettings(this,
                new android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                "请在系统设置中查看后台耗电管理"));
        panel.addView(battery);
        TextView bgHint = new TextView(this);
        bgHint.setText("若待机后唤醒失效，请检查系统自启动和后台耗电设置。可手动启动前台通知，断开无障碍后会停止。通知不能保证系统一直保留进程。");
        panel.addView(bgHint);
        LinearLayout controls = new LinearLayout(this);
        panel.addView(controls);
        CheckBox dismiss = new CheckBox(this);
        dismiss.setText("自动关闭小V浮层（优先点击已核验的面板背景）");
        dismiss.setChecked(prefs.getBoolean("dismiss",false));
        CheckBox back = new CheckBox(this);
        back.setText("小V仍遮挡时尝试一次系统返回（焦点突变可能误退其他应用）");
        back.setEnabled(dismiss.isChecked());
        back.setChecked(dismiss.isChecked() && prefs.getBoolean("panelBack",false));
        back.setOnCheckedChangeListener((v,on) -> prefs.edit().putBoolean("panelBack",on).apply());
        dismiss.setOnCheckedChangeListener((v,on) -> {
            if (!on) back.setChecked(false);
            back.setEnabled(on);
            prefs.edit().putBoolean("dismiss",on).apply();
        });
        panel.addView(dismiss);
        panel.addView(back);
        chat.setOnCheckedChangeListener((v,on) -> {
            if (on) mic.setChecked(false);
            mic.setEnabled(master.isChecked() && !on);
            prefs.edit().putBoolean("chatgpt", on).apply();
        });
        panel.addView(chat);
        panel.addView(mic);
        TextView micHint = new TextView(this);
        micHint.setText("建议先使用 Gemini 原生收音。关闭自动点击后，Gemini 仍可能自行收音。无法核实来源时会跳过点击，请以悬窗的收音状态为准。");
        panel.addView(micHint);
        heading(panel,"应用排除名单");
        TextView privacy = new TextView(this);
        privacy.setText("自动桥接黑名单 · 每行一个应用包名\n保存后，桥接开启时会检查可交互应用窗口的包名。命中黑名单或无法确认来源时暂停自动唤起和收音。长按搜索条也会检查名单。手动分享不受影响。将 Google 加入名单会阻止所有画圈入口，磁贴和双击电源不识别底层应用。清空后保存可关闭。");
        panel.addView(privacy);
        EditText list = new EditText(this);
        list.setHint("com.example.app");
        list.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        list.setText(String.join("\n",new java.util.TreeSet<>(prefs.getStringSet("blocked",java.util.Collections.emptySet()))));
        panel.addView(list);
        Button save = new Button(this);
        save.setText("保存黑名单");
        save.setOnClickListener(v -> {
            java.util.Set<String> names = new java.util.TreeSet<>();
            int line = 0;
            for (String raw : list.getText().toString().split("\n")) {
                line++;
                String name = raw.trim();
                if (name.isEmpty()) continue;
                if (!BlockedApps.valid(name)) {
                    list.setError("第 " + line + " 行包名无效，未保存");
                    return;
                }
                names.add(name);
            }
            prefs.edit().putStringSet("blocked",names).apply();
            list.setText(String.join("\n",names));
            Toast.makeText(this,"已保存 " + names.size() + " 个包名",Toast.LENGTH_SHORT).show();
        });
        panel.addView(save);
        heading(panel,"画圈搜索");
        CheckBox circle = new CheckBox(this);
        circle.setText("启用画圈搜索（向 Google 分享屏幕和截图）");
        circle.setFilterTouchesWhenObscured(true);
        circle.setChecked(prefs.getBoolean("circle",false));
        CheckBox power = new CheckBox(this);
        power.setText("提供双击电源键画圈搜索入口（可能影响钱包快捷方式）");
        power.setEnabled(circle.isChecked());
        power.setChecked(DoublePower.enabled(this));
        power.setOnCheckedChangeListener((v,on) -> DoublePower.enable(this,on));
        circle.setOnCheckedChangeListener((v,on) -> {
            prefs.edit().putBoolean("circle",on).apply();
            if (!on) { power.setChecked(false); touchBox.setChecked(false); pillBox.setChecked(false); }
            power.setEnabled(on);
        });
        panel.addView(circle);
        Button addTile = new Button(this);
        addTile.setText("添加画圈搜索到控制中心");
        addTile.setFilterTouchesWhenObscured(true);
        addTile.setOnClickListener(v -> CircleTile.offer(this));
        panel.addView(addTile);
        panel.addView(power);
        TextView note = new TextView(this);
        note.setText("添加磁贴不会开启画圈或分享屏幕。若系统未弹出确认框，可在控制中心编辑磁贴。系统可能向 Google 云端提供返回后的屏幕和截图，请勿切到敏感页面。磁贴无需无障碍，可在隐私设置选择每次询问。双击电源始终确认。语音请求后 3 秒、画圈请求后 2 秒内暂停重复触发。");
        panel.addView(note);
        pillBox = new CheckBox(this);
        pillBox.setFilterTouchesWhenObscured(true);
        pillBox.setText("显示导航栏上方的长按搜索条（需桥接和画圈搜索，长按会向 Google 分享屏幕和截图，可能上传云端）");
        pillBox.setChecked(prefs.getBoolean("pill",false));
        pillBox.setOnCheckedChangeListener((v,on) -> {
            if (on && (!circle.isChecked() || !master.isChecked())) {
                pillBox.setChecked(false);
                Toast.makeText(this,"请先开启小V桥接和画圈搜索",Toast.LENGTH_SHORT).show();
                return;
            }
            prefs.edit().putBoolean("pill",on).apply();
        });
        panel.addView(pillBox);
        CheckBox raised = new CheckBox(this);
        raised.setText("将搜索条再上移一档（避免与底部手势重叠）");
        raised.setFilterTouchesWhenObscured(true);
        raised.setChecked(prefs.getBoolean("raisedPill",false));
        raised.setOnCheckedChangeListener((v,on) -> prefs.edit().putBoolean("raisedPill",on).apply());
        panel.addView(raised);
        Button position = new Button(this);
        position.setFilterTouchesWhenObscured(true);
        String[] sides = {"居中","靠左","靠右"};
        int selected = PillPlacement.side(prefs.getInt("pillSide",0));
        position.setText("搜索条位置 · "+sides[selected]);
        position.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle("搜索条位置").setSingleChoiceItems(sides,PillPlacement.side(prefs.getInt("pillSide",0)),
                        (dialog,index) -> {
                            dialog.dismiss();
                            prefs.edit().putInt("pillSide",index).apply();
                            position.setText("搜索条位置 · "+sides[index]);
                        }).setNegativeButton("取消",null).show());
        panel.addView(position);
        TextView hint = new TextView(this);
        hint.setText("先避开私人内容，再按住下方“长按搜索”约半秒。若遮挡操作，可换边或上移。");
        panel.addView(hint);
        addCalibration(panel,circle);
        heading(panel,"权限、快捷方式与诊断");
        access = new AccessPanel(this,panel,controls,this::refreshSoon);
        ScrollView scroll = new ScrollView(this);
        scroll.setFilterTouchesWhenObscured(true);
        scroll.addView(panel);
        setContentView(scroll);
        if (saved == null && getIntent().getBooleanExtra("circleSettings",false))
            scroll.post(() -> scroll.scrollTo(0,Math.max(0,circle.getTop()-pad*2)));
    }
}
