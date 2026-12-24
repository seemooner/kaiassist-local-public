package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.net.*;
import android.os.SystemClock;
import android.view.ViewGroup;
import android.widget.*;
import java.security.MessageDigest;

final class FlClash {
    static final String PACKAGE = "com.follow.clash";
    private static final ComponentName QUICK = new ComponentName(PACKAGE, PACKAGE + ".QuickActionActivity");
    private static final ProxyStartPolicy budget = new ProxyStartPolicy();

    private static SharedPreferences settings(Context c) {
        return c.getSharedPreferences("flclash", Context.MODE_PRIVATE);
    }

    private static String signer(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            PackageInfo app = pm.getPackageInfo(PACKAGE, PackageManager.GET_SIGNING_CERTIFICATES);
            ActivityInfo entry = pm.getActivityInfo(QUICK, 0);
            if (!PACKAGE.equals(app.packageName) || !"0.9.6".equals(app.versionName)
                    || !app.applicationInfo.enabled || !entry.enabled || !entry.exported
                    || entry.permission != null || !PACKAGE.equals(entry.packageName)
                    || !QUICK.getClassName().equals(entry.name) || entry.targetActivity != null
                    || entry.applicationInfo.uid != app.applicationInfo.uid
                    || app.signingInfo == null || app.signingInfo.hasMultipleSigners()) return null;
            Signature[] certs = app.signingInfo.getApkContentsSigners();
            if (certs == null || certs.length != 1) return null;
            return AppTrust.digest(MessageDigest.getInstance("SHA-256"), certs[0]);
        } catch (Exception unavailable) {
            return null;
        }
    }

    private static final ProxyFeedback feedback = new ProxyFeedback();

    static boolean trusted(Context c) {
        String pin = settings(c).getString("signer", null);
        return pin != null && pin.equals(signer(c));
    }

    static CompatibilityInfo.ProxyState compatState(Context c) {
        String pin = settings(c).getString("signer", null);
        String current = signer(c);
        if (pin != null) {
            return pin.equals(current)
                    ? CompatibilityInfo.ProxyState.ENABLED_TRUSTED
                    : CompatibilityInfo.ProxyState.PAUSED_MISMATCH;
        }
        return current == null
                ? CompatibilityInfo.ProxyState.UNAVAILABLE
                : CompatibilityInfo.ProxyState.DISABLED;
    }

    static void reset() {
        ProxyWatch.cancel();
        budget.invalidate();
        feedback.clear();
    }

    static void finishObservation(long issued, long now, boolean seen) {
        if (seen) budget.observed(issued, now);
        feedback.record(now, seen ? "OBSERVED" : "UNCONFIRMED");
    }

    static String summary(Context c) {
        if (!settings(c).contains("signer")) return "智能代理联动 · 已关闭";
        if (!trusted(c)) return "智能代理联动 · 已暂停，请核对版本和签名";
        return "智能代理联动 · 已启用\n" + feedback.message(SystemClock.elapsedRealtime());
    }

    private static UiTokens tokensFor(Activity a) {
        if (a instanceof ThemedActivity) return ((ThemedActivity) a).tokens;
        int mode = a.getSharedPreferences("appearance", Context.MODE_PRIVATE).getInt("mode", 0);
        boolean night = (a.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        return new UiTokens(new Palette(mode, night));
    }

    static void show(Activity a, Runnable refresh) {
        SharedPreferences prefs = settings(a);
        String pin = prefs.getString("signer", null);
        String current = signer(a);
        UiTokens t = tokensFor(a);

        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = UiWidgets.dp(a, 14);
        content.setPadding(pad, UiWidgets.dp(a, 8), pad, pad);

        content.addView(UiWidgets.sectionTitle(a, t, "兼容与信任状态"));
        LinearLayout trustCard = UiWidgets.card(a, t);
        TextView ttv = new TextView(a);
        ttv.setTextSize(13.5f);
        ttv.setTextColor(t.base.ink);
        ttv.setLineSpacing(UiWidgets.dp(a, 3), 1f);
        ttv.setPadding(pad, pad, pad, pad);
        if (pin != null) {
            ttv.setText(CompatibilityInfo.proxyLine(compatState(a)));
        } else if (current == null) {
            ttv.setText("未启用：需要可用的 FlClash 0.9.6 和快捷启动入口。");
        } else {
            ttv.setText("默认关闭。请核对本机安装来源后信任签名：\nSHA-256\n" + current);
        }
        trustCard.addView(ttv);
        content.addView(trustCard);

        content.addView(UiWidgets.sectionTitle(a, t, "近期联动状态（三项独立）"));
        LinearLayout stateCard = UiWidgets.card(a, t);
        TextView stv = new TextView(a);
        stv.setTextSize(13.5f);
        stv.setTextColor(t.base.ink);
        stv.setLineSpacing(UiWidgets.dp(a, 3), 1f);
        stv.setPadding(pad, pad, pad, pad);
        stv.setText("1. 启动与 VPN 观察：" + (pin != null ? feedback.message(SystemClock.elapsedRealtime()) : "未启用联动")
                + "\n2. 再次唤醒策略：检测到 VPN 后若连接消失，距上次请求满 8 秒再唤醒可提前请求一次（无法区分手动断开与网络波动）。"
                + "\n3. Gemini 是否已联网：不由 KaiAssist 推断，请以 Gemini 实际回答为准。");
        stateCard.addView(stv);
        content.addView(stateCard);

        content.addView(UiWidgets.sectionTitle(a, t, "使用边界"));
        content.addView(UiWidgets.infoBox(a, t,
                "• 仅在通过小V语音或电源键唤醒 Gemini 且未发现 VPN 时请求启动 FlClash。\n"
                        + "• 绝不主动断开已有 VPN，也不发起网络探测。\n"
                        + "• 分应用 VPN 可能不可见，启动可能替换其他连接。\n"
                        + "• OriginOS 6 若无法拉起，请手动核对 KaiAssist 后台弹出界面及 FlClash 关联启动/自启动。"));

        ScrollView scroll = new ScrollView(a);
        scroll.setFilterTouchesWhenObscured(true);
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog.Builder dialog = new AlertDialog.Builder(a)
                .setTitle("智能代理联动 · FlClash")
                .setView(scroll)
                .setNegativeButton("关闭", null);
        if (pin != null) {
            dialog.setPositiveButton("关闭联动", (d, w) -> {
                prefs.edit().remove("signer").apply();
                reset();
            });
        } else if (current != null) {
            dialog.setPositiveButton("信任并启用", (d, w) -> {
                if (current.equals(signer(a))) prefs.edit().putString("signer", current).apply();
            });
        }
        UiGuards.protect(dialog.setOnDismissListener(d -> {
            if (!a.isFinishing() && !a.isDestroyed()) refresh.run();
        }).show(), true);
    }

    // ADB diagnostic only. One fixed outcome, no identifiers or exception text.
    private static long until;
    private static String outcome;
    static synchronized String arm() {
        until = SystemClock.elapsedRealtime() + 120000;
        outcome = null;
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(FlClash::report, 120000);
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
        else feedback.record(SystemClock.elapsedRealtime(), code);
        return false;
    }

    // A successful dispatch says nothing about tunnel readiness.
    @SuppressWarnings("deprecation")
    static boolean request(BridgeService service, long issued) {
        ProxyWatch.cancel();
        String stage = "PREFS";
        try {
            String pin = settings(service).getString("signer", null);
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
                state.observe(active.equals(network), false, true,
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED));
            }
            stage = "RECHECK";
            if (!service.proxyAllowed()) return result("BRIDGE_DENIED");
            if (!pin.equals(settings(service).getString("signer", null))) return result("PIN_CHANGED");
            NetworkCapabilities latest = cm.getNetworkCapabilities(active);
            if (original == null || latest == null) return result("MISSING_DEFAULT");
            if (!latest.equals(original)) return result("CAPABILITIES_CHANGED");
            if (!latest.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return result("NO_INTERNET");
            if (!latest.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return result("UNVALIDATED");
            if (!latest.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)) return result("SUSPENDED");
            if (!latest.hasCapability(NetworkCapabilities.NET_CAPABILITY_FOREGROUND)) return result("BACKGROUND");
            if (latest.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) return result("PORTAL");
            if (!java.util.Arrays.equals(visible, cm.getAllNetworks())) return result("NETWORKS_CHANGED");
            if (!active.equals(cm.getActiveNetwork())) return result("DEFAULT_CHANGED");
            if (service.locked()) return result("LOCKED");
            long now = SystemClock.elapsedRealtime();
            if (!state.claim(budget, issued, now, true, true, true, true))
                return result(now - issued > ProxyNetworks.MAX_DISPATCH_MS ? "LATE" : "BUDGET_OR_DUPLICATE");
            stage = "DISPATCH";
            service.startActivity(new Intent("com.follow.clash.action.START").setComponent(QUICK)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            result("REQUEST_SENT");
            try {
                ProxyWatch.begin(service, now);
            } catch (RuntimeException unavailable) {
                // An observation failure must not change the already issued launch.
                ProxyWatch.cancel();
                feedback.record(now, "UNCONFIRMED");
            }
            return true;
        } catch (RuntimeException unavailable) {
            return result(stage + (unavailable instanceof SecurityException ? "_DENIED" : "_ERROR"));
        }
    }
}
