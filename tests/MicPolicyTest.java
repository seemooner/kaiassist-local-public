package io.github.seemooner.kaiassistlocal;

public final class MicPolicyTest {
    private static final String GOOGLE = "com.google.android.googlequicksearchbox";
    private static final String GEMINI = "com.google.android.apps.bard";

    public static void main(String[] args) {
        MicPolicy gate = new MicPolicy();
        assert !gate.tryConsume(0, GOOGLE, "麦克风", true, true);
        gate.arm(0);
        assert gate.tryConsume(0, GOOGLE, "麦克风", true, true);
        assert !gate.tryConsume(0, GOOGLE, "麦克风", true, true);
        gate.arm(10);
        for (String pkg : new String[]{null, "", GOOGLE + ".fake", "com.android.systemui"}) {
            assert !gate.tryConsume(11, pkg, "Microphone", true, true);
        }
        for (String label : new String[]{null, "", "Stop", "Listening", "Stop microphone",
                "Mute microphone", "停止收音", "正在聆听", "打开麦克风设置", "语音"}) {
            assert !gate.tryConsume(12, GEMINI, label, true, true);
        }
        assert !gate.tryConsume(13, GEMINI, "Microphone", false, true);
        assert !gate.tryConsume(14, GEMINI, "Microphone", true, false);
        assert gate.tryConsume(3010, GEMINI, "microphone", true, true);
        gate.arm(4000);
        assert !gate.tryConsume(7001, GOOGLE, "Voice input", true, true);
        assert !gate.tryConsume(6999, GOOGLE, "Voice input", true, true);
        gate.arm(8000);
        assert !gate.tryConsume(8010, GOOGLE, null, true, true);
        assert !gate.tryConsume(8009, GOOGLE, "语音输入", true, true);
        assert !gate.tryConsume(8011, GOOGLE, "语音输入", true, true);
        gate.arm(9000);
        assert gate.tryConsume(9001, GOOGLE, "Voice input", true, true);
        gate.arm(9000);
        assert !gate.tryConsume(9002, GEMINI, "麦克风", true, true);
        gate.arm(Long.MAX_VALUE);
        assert gate.tryConsume(Long.MAX_VALUE, GEMINI, "语音输入", true, true);
        System.out.println("MicPolicy tests passed");
    }
}
