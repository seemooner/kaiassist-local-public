package io.github.seemooner.kaiassistlocal;

import android.app.KeyguardManager;
import android.content.*;
import android.os.*;
import java.util.Collections;

/** All launch paths run on the main looper. Only a separately enabled circle may share context. */
final class AssistantDispatch {
    private static final AssistantActions actions = new AssistantActions();

    enum Result {
        MIC_SOURCE_SKIPPED("未核实原窗口，已跳过自动点击，请手动收音"),
        MIC_PENDING("等待核验麦克风按钮"),
        MIC_SKIPPED("未确认可安全点击的麦克风按钮"),
        MIC_SENT("已发送一次麦克风点击，收音以实际界面为准"),
        MIC_FAILED("麦克风点击未获接受"),
        SEARCH_SENT("系统已接受画圈请求，请核对实际界面"),
        NATIVE_VOICE("已请求助手，KaiAssist 自动点击已关闭，收音以 Gemini 界面为准"),
        SEARCH_BUSY("请稍后重试，上一次助手操作尚未结束"),
        SEARCH_GUARD("画圈未发送，请检查解锁状态、画圈开关、默认助手和排除名单"),
        SEARCH_BLOCKED("当前前台应用位于排除名单中，已阻止画圈搜索"),
        SEARCH_SOURCE_UNKNOWN("未能核实前台应用来源，因已配置排除名单已中止本次画圈"),
        SEARCH_CHANGED("画圈未发送，来源或授权已变化，或操作已超时"),
        SEARCH_SERVICE("画圈未发送，系统助手服务不可用"),
        SEARCH_API("画圈接口不可用，系统版本可能不兼容"),
        SEARCH_DENIED("画圈请求受到系统权限限制"),
        SEARCH_REJECTED("助手服务未接受画圈请求"),
        SEARCH_UNKNOWN("无法确认画圈结果，未自动重试");
        final String label;
        Result(String label) { this.label = label; }
    }

    private static Result recent;
    private static long at;
    static void record(Result result) {
        at = SystemClock.elapsedRealtime();
        recent = result;
    }

    static String recent() {
        long age = SystemClock.elapsedRealtime()-at;
        if (recent == null || age < 0 || age >= 120000) return "";
        Result value = recent == Result.MIC_PENDING && age >= 3000 ? Result.MIC_SKIPPED : recent;
        return "\n最近一次 · "+value.label;
    }

    static boolean available() { return actions.ready(SystemClock.elapsedRealtime()); }

    static boolean unlocked(Context c) {
        KeyguardManager key = c.getSystemService(KeyguardManager.class);
        PowerManager power = c.getSystemService(PowerManager.class);
        return key != null && !key.isKeyguardLocked() && !key.isDeviceLocked()
                && power != null && power.isInteractive();
    }

    static boolean allowed(Context c,boolean circle) {
        try {
            SharedPreferences p = c.getSharedPreferences("bridge",0);
            return (!circle || p.getBoolean("circle",false))
                    && !p.getStringSet("blocked",Collections.emptySet()).contains(AppTrust.GOOGLE)
                    && GoogleSession.selected(c) && AppTrust.trusted(c,AppTrust.GOOGLE) && unlocked(c);
        } catch (RuntimeException unavailable) { return false; }
    }

    static boolean voice(Context c) {
        return available() && allowed(c,false) && actions.voice(SystemClock.elapsedRealtime(),true);
    }

    static boolean circle(Context c) {
        return allowed(c,true) && actions.circle(SystemClock.elapsedRealtime(),true);
    }
}
