package io.github.seemooner.kaiassistlocal;

/** Main looper only. Keep the last outcome separately from the first ADB diagnostic. */
final class ProxyFeedback {
    private String code;
    private long at;

    void clear() { code = null; }

    void record(long now,String value) {
        at = now;
        code = value;
    }

    String message(long now) {
        if (code == null || now < at || now-at >= 120000L) {
            clear();
            return "暂无近期记录";
        }
        switch (code) {
            case "REQUEST_SENT": return now-at < 8000 ? "已请求启动，等待检查" : "已请求启动，连接未确认";
            case "OBSERVED": return "请求后曾检测到 VPN，未验证联网";
            case "UNCONFIRMED": return "请求后未确认 VPN，请检查 FlClash；OriginOS 请核对后台弹出界面及关联启动";
            case "VPN_VISIBLE": return "已发现 VPN，未请求启动";
            case "BUDGET_OR_DUPLICATE": return "短时间重复唤醒，已跳过启动";
            case "DISPATCH_DENIED":
            case "DISPATCH_ERROR": return "启动失败，请检查后台启动权限";
            case "NO_ACTIVE":
            case "NO_INTERNET":
            case "UNVALIDATED":
            case "PORTAL": return "网络未就绪，已跳过启动";
            case "LATE": return "唤醒时间不足，已跳过启动";
            case "LOCKED":
            case "BRIDGE_DENIED": return "桥接条件不满足，已跳过启动";
            default: return "无法确认启动条件，已跳过启动";
        }
    }
}
