package io.github.seemooner.kaiassistlocal;

/** Unified plain-Chinese descriptions for overlay requests and observations (no raw enum names). */
final class OverlayResultText {
    private OverlayResultText() {}

    static boolean needsAssistantReset(OverlayObservation.State state) {
        return state == OverlayObservation.State.REJECTED || state == OverlayObservation.State.UNCONFIRMED;
    }

    static String fromObservation(OverlayObservation.State state) {
        if (state == null) return "悬窗状态待验证";
        switch (state) {
            case REJECTED:
                return "上次悬窗请求未被系统接受，请打开诊断核查或重置默认数字助理";
            case PENDING:
                return "已发起悬窗请求，请观察是否弹出，5 秒后可刷新状态";
            case UNCONFIRMED:
                return "请求已接受，但 5 秒内未观察到悬窗；如近期更新过 Google/Gemini，请打开诊断按指引重置默认数字助理";
            case OBSERVED:
                return "近期已观察到 Google 助手悬窗事件";
            default:
                return "悬窗状态待验证";
        }
    }

    static String fromRequestName(String resultName) {
        if (resultName == null) return "请求结果未知，请以实际画面为准";
        switch (resultName) {
            case "ACCEPTED":
                return "系统已接受悬窗请求；若 5 秒内未弹出，请打开诊断检查默认数字助理";
            case "REJECTED":
                return "系统未接受本次悬窗请求，请检查默认数字助理设置";
            case "LOCKED":
                return "当前处于锁屏或熄屏状态，解锁后再试";
            case "NOT_GOOGLE":
                return "未确认 Google 为默认数字助理或应用校验未通过";
            case "DENIED":
                return "系统拒绝了悬窗请求权限";
            case "UNAVAILABLE":
                return "当前设备或系统服务暂不支持悬窗直呼";
            case "UNSUPPORTED":
                return "系统接口版本不匹配，无法直接唤起悬窗";
            case "ERROR":
                return "调用助手服务时出错，请检查系统默认助手状态";
            default:
                return "请求结果未知，请以实际画面为准";
        }
    }
}
