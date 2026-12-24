package io.github.seemooner.kaiassistlocal;

/** Deterministic setup checklist and home/bridge CTA state machine. */
final class SetupStepper {
    enum Tone { NEUTRAL, READY, ERROR }
    enum StepState { DONE, ACTIVE, TODO, ERROR }
    enum PrimaryAction {
        OPEN_ASSISTANT_SETTINGS,
        OPEN_ACCESSIBILITY,
        OPEN_BLOCKED,
        RETRY_CONFIG,
        ENABLE_BRIDGE,
        TEST_OVERLAY,
        OPEN_DIAGNOSTICS,
        OPEN_CHATGPT
    }

    static final class Step {
        final String title, detail;
        final StepState state;

        Step(String title, String detail, StepState state) {
            this.title = title;
            this.detail = detail;
            this.state = state;
        }
    }

    static final class Snapshot {
        final Tone tone;
        final String bridgeLine, overlayLine;
        final PrimaryAction primaryAction;
        final String primaryLabel;
        final boolean configured, guideCollapsedByDefault, showFirstRunHint;
        final Step[] steps;

        Snapshot(Tone tone, String bridgeLine, String overlayLine, PrimaryAction primaryAction,
                 String primaryLabel, boolean configured, boolean guideCollapsedByDefault,
                 boolean showFirstRunHint, Step[] steps) {
            this.tone = tone;
            this.bridgeLine = bridgeLine;
            this.overlayLine = overlayLine;
            this.primaryAction = primaryAction;
            this.primaryLabel = primaryLabel;
            this.configured = configured;
            this.guideCollapsedByDefault = guideCollapsedByDefault;
            this.showFirstRunHint = showFirstRunHint;
            this.steps = steps;
        }
    }

    private SetupStepper() {}

    static Snapshot evaluate(boolean masterOn, boolean accConnected, boolean accConfiguring,
                             boolean accFailed, Boolean accEnabledInSettings, boolean chatgptMode,
                             boolean googleSelected, boolean blockedHasGoogle,
                             OverlayObservation.State overlayState, boolean overlaySupported) {
        OverlayObservation.State obs = overlayState == null ? OverlayObservation.State.NONE : overlayState;
        boolean targetReady = chatgptMode || (googleSelected && !blockedHasGoogle);
        boolean configured = masterOn && accConnected && !accFailed && !accConfiguring && targetReady;

        String bridgeLine;
        Tone tone;
        if (!masterOn) {
            bridgeLine = (!accConnected && Boolean.TRUE.equals(accEnabledInSettings))
                    ? "小V桥接已关闭 · 无障碍已授权，等待系统连接"
                    : "小V桥接已关闭";
            tone = Tone.NEUTRAL;
        } else if (accFailed) {
            bridgeLine = "无障碍配置未完成，桥接已暂停";
            tone = Tone.ERROR;
        } else if (accConfiguring) {
            bridgeLine = "正在恢复无障碍配置，请稍后刷新";
            tone = Tone.NEUTRAL;
        } else if (!accConnected) {
            bridgeLine = Boolean.TRUE.equals(accEnabledInSettings)
                    ? "无障碍已授权，等待系统连接"
                    : "桥接已开启，等待无障碍授权";
            tone = Tone.NEUTRAL;
        } else if (!chatgptMode && blockedHasGoogle) {
            bridgeLine = "Google 位于排除名单，已暂停自动唤起";
            tone = Tone.ERROR;
        } else if (!chatgptMode && !googleSelected) {
            bridgeLine = "桥接已连接 · 未确认 Google 默认数字助理";
            tone = Tone.NEUTRAL;
        } else {
            bridgeLine = chatgptMode ? "桥接已连接 · ChatGPT 模式" : "桥接已连接 · 等待小V触发";
            tone = (obs == OverlayObservation.State.REJECTED || obs == OverlayObservation.State.UNCONFIRMED)
                    && !chatgptMode ? Tone.ERROR : Tone.READY;
        }

        String overlayLine;
        if (chatgptMode) {
            overlayLine = "ChatGPT 模式不唤起悬窗，语音需在应用内手动开始";
        } else if (blockedHasGoogle) {
            overlayLine = "Google 在排除名单中，自动唤起与悬窗测试已停用";
        } else if (!overlaySupported) {
            overlayLine = "当前机型仅支持打开已校验的 Gemini 应用";
        } else {
            overlayLine = OverlayResultText.fromObservation(obs);
        }

        PrimaryAction action;
        String label;
        if (masterOn && accFailed) {
            action = PrimaryAction.RETRY_CONFIG;
            label = "重试桥接配置";
        } else if (masterOn && !chatgptMode && blockedHasGoogle) {
            action = PrimaryAction.OPEN_BLOCKED;
            label = "查看应用排除名单";
        } else if (!chatgptMode && !googleSelected) {
            action = PrimaryAction.OPEN_ASSISTANT_SETTINGS;
            label = "设置默认数字助理";
        } else if (masterOn && accConfiguring) {
            action = PrimaryAction.OPEN_DIAGNOSTICS;
            label = "查看连接状态";
        } else if (!accConnected) {
            if (Boolean.TRUE.equals(accEnabledInSettings)) {
                action = PrimaryAction.OPEN_DIAGNOSTICS;
                label = "查看无障碍连接诊断";
            } else {
                action = PrimaryAction.OPEN_ACCESSIBILITY;
                label = "前往系统授权无障碍";
            }
        } else if (!masterOn) {
            action = PrimaryAction.ENABLE_BRIDGE;
            label = "开启小V桥接";
        } else if (chatgptMode) {
            action = PrimaryAction.OPEN_CHATGPT;
            label = "打开 ChatGPT";
        } else if (obs == OverlayObservation.State.REJECTED || obs == OverlayObservation.State.UNCONFIRMED) {
            action = PrimaryAction.OPEN_DIAGNOSTICS;
            label = "打开诊断与恢复";
        } else if (overlaySupported) {
            action = PrimaryAction.TEST_OVERLAY;
            label = "测试 Google 助手悬窗";
        } else {
            action = PrimaryAction.OPEN_DIAGNOSTICS;
            label = "运行诊断与恢复";
        }

        Step s0 = new Step("选择目标助手",
                chatgptMode ? "已选 ChatGPT 官方应用" : "已选 Google（可在应用内选 Gemini）",
                StepState.DONE);

        Step s1;
        if (chatgptMode) {
            s1 = new Step("默认数字助理", "ChatGPT 模式无需更改默认助手", StepState.DONE);
        } else if (blockedHasGoogle) {
            s1 = new Step("默认数字助理", "Google 位于排除名单，已暂停自动唤起", StepState.ERROR);
        } else if (googleSelected) {
            s1 = new Step("默认数字助理", "系统当前已指向 Google", StepState.DONE);
        } else {
            s1 = new Step("默认数字助理", "请在系统设置中将 Google 设为默认",
                    action == PrimaryAction.OPEN_ASSISTANT_SETTINGS ? StepState.ACTIVE : StepState.TODO);
        }

        Step s2;
        if (masterOn && accFailed) {
            s2 = new Step("无障碍权限", "当前配置未完成，请点击重试", StepState.ERROR);
        } else if (accConnected) {
            s2 = new Step("无障碍权限", "无障碍服务已连接", StepState.DONE);
        } else if (accConfiguring && masterOn) {
            s2 = new Step("无障碍权限", "正在恢复无障碍配置", StepState.ACTIVE);
        } else if (Boolean.TRUE.equals(accEnabledInSettings)) {
            s2 = new Step("无障碍权限", "已授权，等待系统连接",
                    action == PrimaryAction.OPEN_DIAGNOSTICS ? StepState.ACTIVE : StepState.TODO);
        } else {
            s2 = new Step("无障碍权限", "未开启 · 仅用于识别小V面板与校验来源",
                    action == PrimaryAction.OPEN_ACCESSIBILITY ? StepState.ACTIVE : StepState.TODO);
        }

        Step s3;
        if (masterOn && accFailed) {
            s3 = new Step("开启小V桥接", "暂停中 · 待配置恢复后继续", StepState.ERROR);
        } else if (masterOn) {
            s3 = new Step("开启小V桥接", "已开启", StepState.DONE);
        } else {
            s3 = new Step("开启小V桥接", "已关闭 · 开启后才响应唤醒",
                    action == PrimaryAction.ENABLE_BRIDGE ? StepState.ACTIVE : StepState.TODO);
        }

        Step s4;
        if (chatgptMode) {
            s4 = new Step("验证助手悬窗", "ChatGPT 模式无需悬窗验证", StepState.DONE);
        } else if (!overlaySupported) {
            s4 = new Step("验证助手悬窗", "当前机型仅打开已校验的 Gemini 应用", StepState.DONE);
        } else if (blockedHasGoogle) {
            s4 = new Step("验证助手悬窗", "请先从排除名单移除 Google", StepState.TODO);
        } else if (obs == OverlayObservation.State.OBSERVED) {
            s4 = new Step("验证助手悬窗", "近期已观察到悬窗事件", StepState.DONE);
        } else if (obs == OverlayObservation.State.PENDING) {
            s4 = new Step("验证助手悬窗", "已发起请求，等待 5 秒观察", StepState.ACTIVE);
        } else if (obs == OverlayObservation.State.REJECTED || obs == OverlayObservation.State.UNCONFIRMED) {
            s4 = new Step("验证助手悬窗", "未观察到悬窗，请打开诊断排查", StepState.ERROR);
        } else {
            s4 = new Step("验证助手悬窗", "建议先用 Gemini 原生收音验证",
                    action == PrimaryAction.TEST_OVERLAY ? StepState.ACTIVE : StepState.TODO);
        }

        return new Snapshot(tone, bridgeLine, overlayLine, action, label,
                configured, configured, !configured, new Step[]{s0, s1, s2, s3, s4});
    }
}
