package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.net.*;
import android.os.SystemClock;
import java.security.MessageDigest;

final class FlClash {
    static final String PACKAGE = "com.follow.clash";
    private static final ComponentName QUICK = new ComponentName(PACKAGE,PACKAGE+".QuickActionActivity");
    private static final ProxyStartPolicy budget = new ProxyStartPolicy();

    private static SharedPreferences settings(Context c) {
        return c.getSharedPreferences("flclash",Context.MODE_PRIVATE);
    }

    private static String signer(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            PackageInfo app = pm.getPackageInfo(PACKAGE,PackageManager.GET_SIGNING_CERTIFICATES);
            ActivityInfo entry = pm.getActivityInfo(QUICK,0);
            if (!PACKAGE.equals(app.packageName) || !"0.9.6".equals(app.versionName)
                    || !app.applicationInfo.enabled || !entry.enabled || !entry.exported
                    || entry.permission != null || !PACKAGE.equals(entry.packageName)
                    || !QUICK.getClassName().equals(entry.name) || entry.targetActivity != null
                    || entry.applicationInfo.uid != app.applicationInfo.uid
                    || app.signingInfo == null || app.signingInfo.hasMultipleSigners()) return null;
            Signature[] certs = app.signingInfo.getApkContentsSigners();
            if (certs == null || certs.length != 1) return null;
            return AppTrust.digest(MessageDigest.getInstance("SHA-256"),certs[0]);
        } catch (Exception unavailable) {
            return null;
        }
    }

    private static final ProxyFeedback feedback = new ProxyFeedback();

    static boolean trusted(Context c) {
        String pin = settings(c).getString("signer",null);
        return pin != null && pin.equals(signer(c));
    }

    static void reset() {
        ProxyWatch.cancel();
        budget.invalidate();
        feedback.clear();
    }

    static void finishObservation(long issued,long now,boolean seen) {
        if (seen) budget.observed(issued,now);
        feedback.record(now,seen ? "OBSERVED" : "UNCONFIRMED");
    }

    static String summary(Context c) {
        if (!settings(c).contains("signer")) return "智能代理联动 · 已关闭";
        if (!trusted(c)) return "智能代理联动 · 已暂停，请核对版本和签名";
        return "智能代理联动 · 已启用\n"+feedback.message(SystemClock.elapsedRealtime());
    }

    static void show(Activity a,Runnable refresh) {
        SharedPreferences prefs = settings(a);
        String pin = prefs.getString("signer",null);
        String current = signer(a);
        AlertDialog.Builder dialog = new AlertDialog.Builder(a).setTitle("智能代理联动 · FlClash")
                .setNegativeButton("取消",null);
        if (pin != null) {
            dialog.setMessage((pin.equals(current) ? "已启用" : "已暂停 · 版本、签名或入口不匹配，请关闭联动后重新核对")
                    +"\n近期结果 · "+feedback.message(SystemClock.elapsedRealtime())
                    +"\n检测到 VPN 后若连接消失，距上次请求满 8 秒再唤醒可提前请求一次。无法区分手动断开与网络波动。"
                    +"\nOriginOS 6 若无法启动，请在系统设置手动核对 KaiAssist 后台弹出界面及 FlClash 关联启动/自启动。关闭联动只会停止以后的启动请求，已连接的 VPN 将保持原状。")
                    .setPositiveButton("关闭联动",(d,w) -> { prefs.edit().remove("signer").apply(); reset(); });
        } else if (current == null) {
            dialog.setMessage("未启用。需要可用的 FlClash 0.9.6 和快捷启动入口。");
        } else {
            dialog.setMessage("默认关闭。通过小V语音或电源键唤醒 Gemini 时，若未发现 VPN，将请求启动 FlClash。使用后不会自动断开。\n\n"
                    +"请先在 FlClash 内配置并完成 VPN 授权。分应用 VPN 可能不可见，启动可能替换其他连接。仅在只使用 FlClash 时启用。断开后再次唤醒可能重新启动。\n\n"
                    +"请核对安装来源。将信任本机版本的签名，未核验官方身份。\nSHA-256\n"+current)
                    .setPositiveButton("信任并启用",(d,w) -> {
                        if (current.equals(signer(a))) prefs.edit().putString("signer",current).apply();
                    });
        }
        UiGuards.protect(dialog.setOnDismissListener(d -> refresh.run()).show(),true);
    }

    // ADB diagnostic only. One fixed outcome, no identifiers or exception text.
    private static long until;
    private static String outcome;
    static synchronized String arm() {
        until = SystemClock.elapsedRealtime()+120000;
        outcome = null;
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(FlClash::report,120000);
        return "ARMED";
    }

    static synchronized String report() {
        if (SystemClock.elapsedRealtime() >= until) {
            outcome = null;
            return "OFF";
        }
        return outcome == null ? "WAITING" : outcome;
    }

    private static synchronized boolean result(String code) {
        if (outcome == null && SystemClock.elapsedRealtime() < until) outcome = code;
        if ("DISABLED".equals(code) || "UNTRUSTED".equals(code) || "PIN_CHANGED".equals(code)) reset();
        else feedback.record(SystemClock.elapsedRealtime(),code);
        return false;
    }

    // A successful dispatch says nothing about tunnel readiness.
    @SuppressWarnings("deprecation")
    static boolean request(BridgeService service,long issued) {
        ProxyWatch.cancel();
        String stage = "PREFS";
        try {
            String pin = settings(service).getString("signer",null);
            if (pin == null) return result("DISABLED");
            if (!pin.equals(signer(service))) return result("UNTRUSTED");
            stage = "ACTIVE";
            ConnectivityManager cm = service.getSystemService(ConnectivityManager.class);
            if (cm == null) return result("NO_MANAGER");
            Network active = cm.getActiveNetwork();
            if (active == null) return result("NO_ACTIVE");
            ProxyNetworks state = new ProxyNetworks();
            stage = "ENUMERATE";
            Network[] visible = cm.getAllNetworks();
            NetworkCapabilities original = null;
            for (Network network : visible) {
                stage = "CAPABILITIES";
                NetworkCapabilities caps = cm.getNetworkCapabilities(network);
                if (caps == null) return result(active.equals(network) ? "DEFAULT_UNKNOWN" : "OTHER_UNKNOWN");
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return result("VPN_VISIBLE");
                if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) return result("VPN_UNCERTAIN");
                if (active.equals(network)) original = caps;
                state.observe(active.equals(network),false,true,
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED));
            }
            stage = "RECHECK";
            if (!service.proxyAllowed()) return result("BRIDGE_DENIED");
            if (!pin.equals(settings(service).getString("signer",null))) return result("PIN_CHANGED");
            NetworkCapabilities latest = cm.getNetworkCapabilities(active);
            if (original == null || latest == null) return result("MISSING_DEFAULT");
            if (!latest.equals(original)) return result("CAPABILITIES_CHANGED");
            if (!latest.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return result("NO_INTERNET");
            if (!latest.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return result("UNVALIDATED");
            if (!latest.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)) return result("SUSPENDED");
            if (!latest.hasCapability(NetworkCapabilities.NET_CAPABILITY_FOREGROUND)) return result("BACKGROUND");
            if (latest.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) return result("PORTAL");
            if (!java.util.Arrays.equals(visible,cm.getAllNetworks())) return result("NETWORKS_CHANGED");
            if (!active.equals(cm.getActiveNetwork())) return result("DEFAULT_CHANGED");
            if (service.locked()) return result("LOCKED");
            long now = SystemClock.elapsedRealtime();
            if (!state.claim(budget,issued,now,true,true,true,true))
                return result(now-issued > ProxyNetworks.MAX_DISPATCH_MS ? "LATE" : "BUDGET_OR_DUPLICATE");
            stage = "DISPATCH";
            service.startActivity(new Intent("com.follow.clash.action.START").setComponent(QUICK)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            result("REQUEST_SENT");
            try {
                ProxyWatch.begin(service,now);
            } catch (RuntimeException unavailable) {
                // An observation failure must not change the already issued launch.
                ProxyWatch.cancel();
                feedback.record(now,"UNCONFIRMED");
            }
            return true;
        } catch (RuntimeException unavailable) {
            return result(stage + (unavailable instanceof SecurityException ? "_DENIED" : "_ERROR"));
        }
    }
}
