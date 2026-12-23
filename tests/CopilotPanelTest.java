package io.github.seemooner.kaiassistlocal;

public final class CopilotPanelTest {
    public static void main(String[] args) {
        String pkg="com.vivo.ai.copilot",cls="android.widget.FrameLayout";
        OriginWindowClassifier c=new OriginWindowClassifier();
        assert !CopilotPanel.candidate(pkg,"com.vivo.ai.copilot.business.settings.activity.JoviSettingsActivity");
        assert !CopilotPanel.candidate("com.vivo.agent",cls);
        assert !CopilotPanel.matches(1,1,1,pkg,true,true,false,false,true);
        assert !CopilotPanel.matches(1,1,1,pkg,true,true,true,false,false);
        assert !CopilotPanel.matches(1,1,2,pkg,true,true,true,true,true);
        assert !CopilotPanel.matches(1,1,1,pkg,false,true,true,true,true);
        assert !CopilotPanel.matches(1,1,1,"wrong",true,true,true,true,true);
        assert CopilotPanel.matches(1,1,1,pkg,true,true,true,false,true);
        assert CopilotPanel.matches(1,1,1,pkg,true,true,false,true,true);
        assert c.panel(0,pkg,cls,false)==OriginWindowClassifier.Kind.IGNORE;
        assert c.panel(1,pkg,cls,true)==OriginWindowClassifier.Kind.PANEL;
        assert c.panel(2,pkg,cls,true)==OriginWindowClassifier.Kind.IGNORE;
        System.out.println("OriginOS panel checks passed");
    }
}
