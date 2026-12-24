package io.github.seemooner.kaiassistlocal;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.Build;
import android.widget.*;
import rikka.shizuku.Shizuku;
import static io.github.seemooner.kaiassistlocal.ShizukuPolicy.State;

final class AccessPanel {
    private final Activity host;
    private final UiTokens tokens;
    private final TextView summary;
    private final Button request;
    private static boolean pending;
    private static long requestedAt;
    private static final int REQUEST = 817;
    private final Shizuku.OnBinderReceivedListener received = this::refresh;
    private final Shizuku.OnBinderDeadListener dead = () -> { pending=false; refresh(); };
    private final Shizuku.OnRequestPermissionResultListener result = (code,grant) -> {
        if (code == REQUEST) { pending=false; refresh(); }
    };

    AccessPanel(Activity a, UiTokens tokens, LinearLayout panel, LinearLayout controls, Runnable changed) {
        host=a;
        this.tokens=tokens;
        controls.setOrientation(LinearLayout.VERTICAL);
        button(controls,"启动前台桥接通知",() -> { monitor(); changed.run(); });
        UiWidgets.addGap(host,controls,8);
        button(controls,"停止前台通知（保留桥接）",() -> {
            host.stopService(new Intent(host,BridgeMonitor.class));
            changed.run();
        });
        UiWidgets.addGap(host,panel,10);
        LinearLayout summaryBox=new LinearLayout(host);
        summaryBox.setBackground(UiWidgets.rounded(host,tokens.surfaceSoft,tokens.divider,12));
        summaryBox.setPadding(UiWidgets.dp(host,12),UiWidgets.dp(host,10),UiWidgets.dp(host,12),UiWidgets.dp(host,10));
        summary=new TextView(host);
        summary.setTextSize(13);
        summary.setTextColor(tokens.base.muted);
        summary.setLineSpacing(UiWidgets.dp(host,2),1f);
        summaryBox.addView(summary);
        panel.addView(summaryBox);
        UiWidgets.addGap(host,panel,10);
        request=button(panel,"申请 Shizuku 授权",() -> UiGuards.protect(new AlertDialog.Builder(host)
                .setTitle("允许申请 Shizuku 权限？")
                .setMessage("基础桥接无需此权限。授权会让应用具备更高系统访问能力。本版本只检查授权状态，不执行 shell。")
                .setNegativeButton("取消",null).setPositiveButton("申请",(d,w)->ask()).show(),true));
        UiWidgets.addGap(host,panel,8);
        button(panel,"添加助手桌面快捷方式",this::pinAssistant);
        UiWidgets.addGap(host,panel,8);
        button(panel,"刷新诊断",this::refresh);
        UiWidgets.addGap(host,panel,8);
        button(panel,"打开系统无障碍设置",() -> UiGuards.openSettings(
                host,new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS),"请手动打开系统无障碍设置"));
        Shizuku.addBinderReceivedListener(received);
        Shizuku.addBinderDeadListener(dead);
        Shizuku.addRequestPermissionResultListener(result);
    }

    void close() {
        Shizuku.removeBinderReceivedListener(received);
        Shizuku.removeBinderDeadListener(dead);
        Shizuku.removeRequestPermissionResultListener(result);
    }

    private Button button(LinearLayout target,String text,Runnable action) {
        Button b=UiWidgets.secondaryButton(host,tokens,text,action);
        target.addView(b);
        return b;
    }
    private void toast(String text) { Toast.makeText(host,text,Toast.LENGTH_LONG).show(); }
    private boolean installed(String pkg) {
        try { return host.getPackageManager().getApplicationInfo(pkg,0).enabled; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private String identity(String pkg) {
        if (!installed(pkg)) return "不可用";
        return AppTrust.trusted(host,pkg) ? "签名匹配" : "未通过校验";
    }

    private State read() {
        boolean valid=BridgeProvider.trusted(host);
        boolean alive=valid && Shizuku.pingBinder();
        boolean supported=alive && !Shizuku.isPreV11();
        boolean granted=supported && Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED;
        return ShizukuPolicy.resolve(valid,alive,granted,supported && !granted
                && !Shizuku.shouldShowRequestPermissionRationale());
    }

    void refresh() {
        if (host.isDestroyed()) return;
        if (pending && android.os.SystemClock.elapsedRealtime()-requestedAt > 60000) pending=false;
        boolean canRequest=false;
        String label;
        try {
            State state=read();
            switch (state) {
                case READY: pending=false; label="已授权"; break;
                case REQUESTABLE: label=pending?"等待授权结果":"可手动申请"; break;
                case STOPPED: pending=false; label="未连接服务"; break;
                case DENIED: label="已拒绝或版本不支持"; break;
                default: label=installed(BridgeProvider.MANAGER_APPLICATION_ID)?"签名未通过，已禁用":"未安装";
            }
            canRequest=state==State.REQUESTABLE && !pending;
        } catch (RuntimeException e) { label="暂时不可用"; }
        request.setEnabled(canRequest);
        request.setTextColor(canRequest ? tokens.base.ink : tokens.base.muted);
        summary.setText("首次使用：选择助手 → 手动授权无障碍 → 启用桥接。\nGoogle 应用 "
                + identity("com.google.android.googlequicksearchbox")
                + " · Gemini " + identity("com.google.android.apps.bard")
                + " · ChatGPT " + identity("com.openai.chatgpt")
                + "\nShizuku（可选）· "+label+"\n前台通知 · "+(BridgeMonitor.running?"运行中":"未运行"));
    }

    private void ask() {
        try {
            if (!ShizukuPolicy.shouldRequest(read(),true,pending)) return;
            requestedAt=android.os.SystemClock.elapsedRealtime();
            pending=true;
            Shizuku.requestPermission(REQUEST);
        } catch (RuntimeException e) { pending=false; toast("请求失败，请检查 Shizuku"); }
        finally { refresh(); }
    }

    private void pinAssistant() {
        ShortcutManager manager = host.getSystemService(ShortcutManager.class);
        boolean chat = host.getSharedPreferences("bridge",0).getBoolean("chatgpt",false);
        String pkg = chat ? "com.openai.chatgpt" : "com.google.android.apps.bard";
        String name = chat ? "ChatGPT" : "Gemini";
        try {
            Intent launch = host.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch == null) { toast("未找到 "+name+" 应用"); return; }
            if (!AppTrust.trusted(host,pkg)) { toast("应用签名未通过校验"); return; }
            if (manager == null || !manager.isRequestPinShortcutSupported()) {
                toast("当前桌面不支持固定快捷方式"); return;
            }
            ShortcutInfo shortcut = new ShortcutInfo.Builder(host,"assistant-"+pkg)
                    .setShortLabel(name)
                    .setIcon(android.graphics.drawable.Icon.createWithResource(host,android.R.drawable.ic_btn_speak_now))
                    .setIntent(new Intent(host,AssistantShortcut.class).setAction(Intent.ACTION_MAIN)
                            .putExtra("chat",chat)).build();
            if (!manager.requestPinShortcut(shortcut,null)) toast("桌面未接受请求");
        } catch (RuntimeException unavailable) { toast("无法添加快捷方式"); }
    }

    private void monitor() {
        if (BridgeService.configuring) { toast("请等待配置完成后再启动通知"); return; }
        if (!BridgeService.connected || !host.getSharedPreferences("bridge",0).getBoolean("on",false)) {
            toast("请先连接无障碍并启用桥接"); return;
        }
        if (Build.VERSION.SDK_INT>=33 && host.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0) {
            toast("允许通知后请再次点击启动");
            host.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},818);
            return;
        }
        if (!host.getSystemService(NotificationManager.class).areNotificationsEnabled()) {
            toast("请先允许通知"); return;
        }
        // Called from foreground Activity click; promotes to foreground inside onStartCommand.
        try { host.startService(new Intent(host,BridgeMonitor.class)); }
        catch (RuntimeException e) { toast("系统未允许启动前台服务"); }
    }
}
