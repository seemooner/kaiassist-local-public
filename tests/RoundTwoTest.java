package io.github.seemooner.kaiassistlocal;

import java.util.Arrays;
import java.util.Collections;
import io.github.seemooner.kaiassistlocal.MicCandidateSelector.Candidate;

public class RoundTwoTest {
    public static void main(String[] args) {
        String vivo = "com.vivo.ai.copilot";
        String google = "com.google.android.googlequicksearchbox";
        OriginWindowClassifier classifier = new OriginWindowClassifier();
        assert classifier.classify(100, vivo, vivo + ".setting.SettingsActivity",true,false)
                == OriginWindowClassifier.Kind.IGNORE;
        String overlay = vivo + ".floating.dialog.AbstractDialog";
        assert classifier.classify(101,vivo,overlay,true,false) != OriginWindowClassifier.Kind.IGNORE;
        assert classifier.classify(102,vivo,overlay,true,false) == OriginWindowClassifier.Kind.IGNORE;
        MicPolicy mic = new MicPolicy();
        mic.arm(101);
        Candidate button = new Candidate(google,"麦克风",true,true,true,false);
        assert MicCandidateSelector.select(Arrays.asList(button,button)) == -1;
        assert MicCandidateSelector.select(Collections.singletonList(button)) == 0;
        assert mic.tryConsume(3101,google,"麦克风",true,true);
        assert !mic.tryConsume(3101,google,"麦克风",true,true);
        System.out.println("Round two policy integration passed");
    }
}
