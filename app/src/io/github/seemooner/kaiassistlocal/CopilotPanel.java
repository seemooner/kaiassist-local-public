package io.github.seemooner.kaiassistlocal;

/** OriginOS 6 reports the same generic root for voice and power. */
final class CopilotPanel {
    static boolean candidate(String pkg,String cls) {
        return "com.vivo.ai.copilot".equals(pkg) && "android.widget.FrameLayout".equals(cls);
    }

    static boolean matches(int eventId,int rootId,int windowId,String rootPackage,
                           boolean focused,boolean active,boolean system,boolean named,boolean full) {
        return eventId >= 0 && eventId == rootId && rootId == windowId && focused && active
                && "com.vivo.ai.copilot".equals(rootPackage) && (named || (system && full));
    }
}
