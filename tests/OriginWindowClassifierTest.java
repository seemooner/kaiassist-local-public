package io.github.seemooner.kaiassistlocal;

import static io.github.seemooner.kaiassistlocal.OriginWindowClassifier.Kind.*;

public class OriginWindowClassifierTest {
    public static void main(String[] args) {
        OriginWindowClassifier c = new OriginWindowClassifier();
        String p = "com.vivo.ai.copilot";
        String voice = p + ".VoiceWakeupDialog";
        for (String cls : new String[]{null,"",p+".VoiceWakeupActivity",p+".SettingsActivity",
                p+".MainActivity",p+".tutorial.VoiceWakeupDialog",voice+"Extra"}) {
            assert c.classify(1,p,cls,true,false) == IGNORE;
        }
        assert c.classify(2,null,voice,true,false) == IGNORE;
        assert c.classify(2,p,voice,false,false) == IGNORE;
        assert c.classify(2,p,voice,true,true) == IGNORE;
        assert c.classify(2,"com.vivo.agent",voice,true,false) == IGNORE;
        assert c.classify(3,p,voice,true,false) == VOICE;
        String a = "com.vivo.agent";
        assert c.classify(1202,a,a+".AudioWakeupDialog",true,false) == IGNORE;
        assert c.classify(1203,a,a+".AudioWakeupDialog",true,false) == VOICE;
        assert c.classify(2403,p,p+".floating.dialog.AbstractDialog",true,false) == POWER;
        System.out.println("Origin window classification passed");
    }
}
