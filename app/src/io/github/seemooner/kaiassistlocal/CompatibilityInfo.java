package io.github.seemooner.kaiassistlocal;

/** Pure formatter separating device, assistant, and FlClash compatibility status. */
final class CompatibilityInfo {
    enum ProxyState { DISABLED, ENABLED_TRUSTED, PAUSED_MISMATCH, UNAVAILABLE }

    private CompatibilityInfo() {}

    static String deviceLine(int sdk, String model) {
        boolean overlay = OverlayPolicy.supported(sdk, model, false);
        boolean circle = CircleGate.fixedRoute(sdk, model);
        if (overlay && circle) {
            return "设备与专用接口：已适配当前机型（悬窗与画圈专用路径可用）";
        }
        return "设备与专用接口：未适配专用路径（仅支持常规打开应用与手动操作）";
    }

    static String assistantLine(boolean chatgptMode, boolean googleSelected,
                                boolean googleTrusted, boolean geminiTrusted,
                                boolean chatgptTrusted) {
        if (chatgptMode) {
            return "助手状态：ChatGPT 模式 · 官方应用" + (chatgptTrusted ? "签名已核验" : "未安装或签名未通过");
        }
        String gStatus = googleTrusted ? "已核验" : "未通过";
        String gmStatus = geminiTrusted ? "已核验" : "未通过";
        String def = googleSelected ? "默认数字助理已指向 Google" : "未确认 Google 默认数字助理";
        return "助手状态：" + def + " · Google " + gStatus + " / Gemini " + gmStatus;
    }

    static String proxyLine(ProxyState state) {
        if (state == null) return "代理联动：状态未知";
        switch (state) {
            case ENABLED_TRUSTED:
                return "代理联动（FlClash 0.9.6）：已启用，版本、入口与本机签名匹配";
            case PAUSED_MISMATCH:
                return "代理联动（FlClash 0.9.6）：已暂停（版本、入口或签名不匹配，需重新核对）";
            case UNAVAILABLE:
                return "代理联动（FlClash 0.9.6）：未启用（未检测到可用的 0.9.6 快捷入口）";
            default:
                return "代理联动（FlClash 0.9.6）：未启用（默认关闭）";
        }
    }
}
