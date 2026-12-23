package io.github.seemooner.kaiassistlocal;

/** Only a fresh state transition into the known overlay can establish a target. */
final class MicWindow {
    private static final String GOOGLE = "com.google.android.googlequicksearchbox";
    private static final String FLOATY =
            "com.google.android.apps.search.assistant.surfaces.voice.robin.ui.floaty.activity.FloatyActivity";

    static boolean floaty(String pkg,String cls) {
        return GOOGLE.equals(pkg) && FLOATY.equals(cls);
    }

    static boolean fresh(long start,long now,long event) {
        return start >= 0 && event >= start && now >= event && now-event <= 500 && now-start < 3000;
    }

    static boolean matches(int previous,int current,boolean state,String pkg,String cls) {
        return current >= 0 && GOOGLE.equals(pkg) && (previous < 0 || current == previous)
                && (state ? floaty(pkg,cls) : previous >= 0);
    }

    static boolean stopControl(String label) {
        return "停止收音".equals(label) || "停止聆听".equals(label) || "停止语音输入".equals(label)
                || "Stop listening".equalsIgnoreCase(label) || "Stop recording".equalsIgnoreCase(label)
                || "结束录音".equals(label) || "停止录音".equals(label);
    }
}
