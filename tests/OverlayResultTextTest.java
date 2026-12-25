package io.github.seemooner.kaiassistlocal;

public final class OverlayResultTextTest {
    private static int checks;

    private static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        String[] rawReq = {"UNAVAILABLE", "LOCKED", "NOT_GOOGLE", "DENIED", "UNSUPPORTED", "ERROR", "REJECTED", "ACCEPTED"};
        for (String name : rawReq) {
            String text = OverlayResultText.fromRequestName(name);
            check(text != null && !text.isEmpty(), "empty text for " + name);
            check(!text.contains(name), "raw enum leaked: " + name + " -> " + text);
        }
        check(!OverlayResultText.fromRequestName(null).isEmpty(), "null request text");
        check(!OverlayResultText.fromRequestName("UNKNOWN_FUTURE").contains("UNKNOWN_FUTURE"), "unknown request leaked");

        for (OverlayObservation.State state : OverlayObservation.State.values()) {
            String text = OverlayResultText.fromObservation(state);
            check(text != null && !text.isEmpty(), "empty text for " + state);
            check(!text.contains(state.name()), "raw observation enum leaked: " + state);
        }
        check(!OverlayResultText.fromObservation(null).isEmpty(), "null observation text");
        check(OverlayResultText.fromRequestName("ACCEPTED").contains("未弹出"), "ACCEPTED must not overclaim display");
        check(OverlayResultText.fromObservation(OverlayObservation.State.OBSERVED).contains("悬窗"), "OBSERVED wording");
        check(OverlayResultText.fromObservation(OverlayObservation.State.UNCONFIRMED).contains("重置默认数字助理"), "UNCONFIRMED reset guidance");
        check(OverlayResultText.needsAssistantReset(OverlayObservation.State.REJECTED), "REJECTED needs reset");
        check(OverlayResultText.needsAssistantReset(OverlayObservation.State.UNCONFIRMED), "UNCONFIRMED needs reset");
        check(!OverlayResultText.needsAssistantReset(OverlayObservation.State.NONE), "NONE no reset");
        check(!OverlayResultText.needsAssistantReset(OverlayObservation.State.PENDING), "PENDING no reset");
        check(!OverlayResultText.needsAssistantReset(OverlayObservation.State.OBSERVED), "OBSERVED no reset");
        check(!OverlayResultText.needsAssistantReset(null), "null no reset");
        System.out.println("OverlayResultTextTest: " + checks + " checks passed");
    }
}
