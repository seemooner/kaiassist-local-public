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

    static void buildSection(Activity a, UiTokens t, LinearLayout host, Runnable onChanged) {
        SharedPreferences prefs = settings(a);
        String pin = prefs.getString("signer", null);
        String current = signer(a);
        CompatibilityInfo.ProxyState state = compatState(a);
        String pill;
        boolean ok = false, warn = false;
        if (state == CompatibilityInfo.ProxyState.ENABLED_TRUSTED) {
            pill = "已启用"; ok = true;
        } else if (state == CompatibilityInfo.ProxyState.PAUSED_MISMATCH) {
            pill = "签名变化已暂停"; warn = true;
        } else if (state == CompatibilityInfo.ProxyState.UNAVAILABLE) {
            pill = "未就绪";
        } else {
            pill = "未启用";
        }

        LinearLayout card = UiWidgets.card(a, t);
        card.addView(UiWidgets.statusPillRow(a, t,
                "FlClash 0.9.6 联动",
                CompatibilityInfo.proxyLine(state),
                pill, ok, warn));
        card.addView(UiWidgets.divider(a, t));
        if (pin != null) {
            card.addView(UiWidgets.kvRow(a, t, "启动与 VPN 观察",
                    feedback.message(SystemClock.elapsedRealtime()), null, false, false));
        } else if (current == null) {
            card.addView(UiWidgets.kvRow(a, t, "安装检查",
                    "未检测到可用的 FlClash 0.9.6 快捷入口", null, false, false));
        } else {
            card.addView(UiWidgets.kvRow(a, t, "待信任证书", "核对来源后启用", null, false, false));
            TextView fp = new TextView(a);
            fp.setText("SHA-256  " + current);
            fp.setTextSize(11.5f);
            fp.setTypeface(android.graphics.Typeface.MONOSPACE);
            fp.setTextColor(t.base.muted);
            fp.setLineSpacing(UiWidgets.dp(a, 2), 1f);
            fp.setPadding(UiWidgets.dp(a, 14), 0, UiWidgets.dp(a, 14), UiWidgets.dp(a, 10));
            card.addView(fp);
        }
        card.addView(UiWidgets.divider(a, t));
        card.addView(UiWidgets.kvRow(a, t, "再次唤醒策略", "VPN 消失后满 8 秒可提前请求一次", null, false, false));
        card.addView(UiWidgets.divider(a, t));
        card.addView(UiWidgets.kvRow(a, t, "Gemini 联网状态", "不由本应用推断", null, false, false));

        if (pin != null) {
            LinearLayout bw = new LinearLayout(a);
            bw.setPadding(UiWidgets.dp(a, 14), UiWidgets.dp(a, 8), UiWidgets.dp(a, 14), UiWidgets.dp(a, 14));
            bw.addView(UiWidgets.secondaryButton(a, t, "关闭代理联动", () ->
                    UiGuards.protect(new AlertDialog.Builder(a)
                            .setTitle("关闭 FlClash 联动？")
                            .setMessage("不会主动断开现有 VPN，仅停止后续唤醒请求。")
                            .setNegativeButton("取消", null)
                            .setPositiveButton("关闭", (d, w) -> {
                                prefs.edit().remove("signer").apply();
                                reset();
                                if (!a.isFinishing() && !a.isDestroyed()) onChanged.run();
                            }).show(), true)));
            card.addView(bw);
        } else if (current != null) {
            LinearLayout bw = new LinearLayout(a);
            bw.setPadding(UiWidgets.dp(a, 14), UiWidgets.dp(a, 8), UiWidgets.dp(a, 14), UiWidgets.dp(a, 14));
            bw.addView(UiWidgets.primaryButton(a, t, "信任并启用联动", () ->
                    UiGuards.protect(new AlertDialog.Builder(a)
                            .setTitle("信任此签名并启用联动？")
                            .setMessage("请确认当前 FlClash 0.9.6 来自可信来源。仅在语音或电源唤醒 Gemini 且未见 VPN 时请求启动，绝不主动断开 VPN。")
                            .setNegativeButton("取消", null)
                            .setPositiveButton("信任并启用", (d, w) -> {
                                if (current.equals(signer(a))) prefs.edit().putString("signer", current).apply();
                                if (!a.isFinishing() && !a.isDestroyed()) onChanged.run();
                            }).show(), true)));
            card.addView(bw);
        }
        host.addView(card);
        UiWidgets.addGap(a, host, 8);
        host.addView(UiWidgets.infoBox(a, t,
                "使用边界：分应用 VPN 可能不可见；绝不发起网络探测或断开现有 VPN。OriginOS 6 若无法拉起，请手动核对后台弹出界面与自启动设置。"));
    }

    static void show(Activity a, Runnable refresh) {
        UiTokens t = tokensFor(a);
        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = UiWidgets.dp(a, 14);
        content.setPadding(pad, UiWidgets.dp(a, 8), pad, pad);
        buildSection(a, t, content, () -> { if (!a.isFinishing() && !a.isDestroyed()) refresh.run(); });
        ScrollView scroll = new ScrollView(a);
        scroll.setFilterTouchesWhenObscured(true);
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        UiGuards.protect(new AlertDialog.Builder(a)
                .setTitle("智能代理联动 · FlClash")
                .setView(scroll)
                .setNegativeButton("关闭", null)
                .setOnDismissListener(d -> { if (!a.isFinishing() && !a.isDestroyed()) refresh.run(); })
                .show(), true);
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
