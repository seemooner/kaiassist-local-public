package io.github.seemooner.kaiassistlocal;

public final class CompatibilityInfoTest {
    private static int checks;

    private static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        String okDev = CompatibilityInfo.deviceLine(36, "V2307A");
        check(okDev.contains("已适配"), "V2307A API 36 supported");
        String badSdk = CompatibilityInfo.deviceLine(35, "V2307A");
        check(badSdk.contains("未适配"), "API 35 unsupported");
        String badModel = CompatibilityInfo.deviceLine(36, "OTHER");
        check(badModel.contains("未适配"), "other model unsupported");

        String chatOk = CompatibilityInfo.assistantLine(true, false, false, false, true);
        check(chatOk.contains("ChatGPT") && chatOk.contains("已核验"), "chatgpt ok");
        String chatBad = CompatibilityInfo.assistantLine(true, true, true, true, false);
        check(chatBad.contains("未通过"), "chatgpt untrusted");
        String gOk = CompatibilityInfo.assistantLine(false, true, true, true, false);
        check(gOk.contains("已指向 Google") && gOk.contains("Google 已核验") && gOk.contains("Gemini 已核验"), "google ok");
        String gMiss = CompatibilityInfo.assistantLine(false, false, false, true, false);
        check(gMiss.contains("未确认 Google") && gMiss.contains("Google 未通过"), "google missing");

        check(CompatibilityInfo.proxyLine(CompatibilityInfo.ProxyState.DISABLED).contains("默认关闭"), "proxy disabled");
        check(CompatibilityInfo.proxyLine(CompatibilityInfo.ProxyState.ENABLED_TRUSTED).contains("已启用"), "proxy enabled");
        check(CompatibilityInfo.proxyLine(CompatibilityInfo.ProxyState.PAUSED_MISMATCH).contains("已暂停"), "proxy paused");
        check(CompatibilityInfo.proxyLine(CompatibilityInfo.ProxyState.UNAVAILABLE).contains("未检测到"), "proxy unavailable");
        check(CompatibilityInfo.proxyLine(null).contains("未知"), "proxy null");

        System.out.println("CompatibilityInfoTest: " + checks + " checks passed");
    }
}
