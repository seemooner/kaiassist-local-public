package io.github.seemooner.kaiassistlocal;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import io.github.seemooner.kaiassistlocal.MicCandidateSelector.Candidate;

public final class MicCandidateSelectorTest {
    private static final String GOOGLE = "com.google.android.googlequicksearchbox";
    private static final String GEMINI = "com.google.android.apps.bard";
    private static int count;

    private static Candidate eligible(String pkg, String label) {
        return new Candidate(pkg, label, true, true, true, false);
    }

    private static void expect(String name, int expected, List<Candidate> candidates) {
        int actual = MicCandidateSelector.select(candidates);
        assert expected == actual : name + ": expected " + expected + ", got " + actual;
        count++;
    }

    public static void main(String[] args) {
        if (!MicCandidateSelectorTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("Run with -ea");
        }
        expect("null list", -1, null);
        expect("empty list", -1, Collections.emptyList());
        expect("null item", -1, Collections.singletonList(null));
        for (String pkg : new String[]{GOOGLE, GEMINI}) {
            for (String label : new String[]{"麦克风", "语音输入", "Microphone", "Voice input", "MICROPHONE", "vOiCe InPuT"}) {
                expect("allowed package and label", 0, Collections.singletonList(eligible(pkg, label)));
            }
        }
        for (String pkg : new String[]{null, "", "com.android.systemui", GOOGLE + ".fake", "COM.google.android.apps.bard", " " + GEMINI}) {
            expect("wrong package", -1, Collections.singletonList(eligible(pkg, "Microphone")));
        }
        for (String label : new String[]{null, "", " ", " Microphone", "Voice input ", "Voice  input", "打开麦克风设置", "停止收音", "正在聆听", "Stop", "Listening", "Stop microphone", "Microphone on", "麦克风：正在收音"}) {
            expect("wrong label", -1, Collections.singletonList(eligible(GEMINI, label)));
        }
        Candidate hidden = new Candidate(GEMINI, "Microphone", false, true, true, false);
        Candidate disabled = new Candidate(GEMINI, "Microphone", true, false, true, false);
        Candidate nonclickable = new Candidate(GEMINI, "Microphone", true, true, false, false);
        Candidate password = new Candidate(GEMINI, "Microphone", true, true, true, true);
        for (Candidate rejected : Arrays.asList(hidden, disabled, nonclickable, password)) {
            expect("rejection flag", -1, Collections.singletonList(rejected));
        }
        Candidate google = eligible(GOOGLE, "麦克风");
        Candidate gemini = eligible(GEMINI, "Voice input");
        expect("mixed original index", 3, Arrays.asList(null, hidden, disabled, gemini, nonclickable, password));
        expect("mixed reordered", 0, Arrays.asList(google, null, disabled, password));
        expect("distinct matches across packages", -1, Arrays.asList(google, hidden, gemini));
        expect("equivalent duplicate matches", -1, Arrays.asList(gemini, eligible(GEMINI, "Voice input")));
        expect("repeated reference is still ambiguous", -1, Arrays.asList(google, google));

        MicPolicy policy = new MicPolicy();
        policy.arm(1000);
        expect("scan without consuming the armed policy", 1, Arrays.asList(hidden, google));
        expect("repeat scan", 1, Arrays.asList(hidden, google));
        assert policy.tryConsume(1001, GOOGLE, "麦克风", true, true) : "selection must not consume the policy";
        assert !policy.tryConsume(1002, GOOGLE, "麦克风", true, true) : "policy still permits only one consumption";
        count += 2;
        System.out.println("MicCandidateSelector tests passed: " + count + " checks");
    }
}
