package io.github.seemooner.kaiassistlocal;

import java.util.*;

public final class BridgeCascadeTest {
    private static int checks;

    private static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError(msg);
    }

    private static final class FakeWriter implements BridgeCascade.Writer {
        final Map<String, Boolean> bools = new HashMap<>();
        final Set<String> removed = new HashSet<>();
        boolean doublePower;
        int doublePowerCalls;

        @Override public void putBoolean(String key, boolean value) { bools.put(key, value); }
        @Override public void remove(String key) { removed.add(key); }
        @Override public void setDoublePowerEnabled(boolean enabled) {
            doublePower = enabled;
            doublePowerCalls++;
        }
    }

    public static void main(String[] args) {
        // Master off clears only on/mic/vtouch/pill and preserves circle & DoublePower
        FakeWriter w1 = new FakeWriter();
        w1.bools.put("on", true);
        w1.bools.put("mic", true);
        w1.bools.put("vtouch", true);
        w1.bools.put("pill", true);
        w1.bools.put("circle", true);
        w1.doublePower = true;
        BridgeCascade.setMaster(w1, false);
        check(!w1.bools.get("on") && !w1.bools.get("mic") && !w1.bools.get("vtouch") && !w1.bools.get("pill"), "master off clears bridge subs");
        check(w1.bools.get("circle") && w1.doublePower && w1.doublePowerCalls == 0, "master off preserves circle & DoublePower");

        // Master on sets ONLY on=true and never revives mic/vtouch/pill
        FakeWriter w2 = new FakeWriter();
        BridgeCascade.setMaster(w2, true);
        check(w2.bools.size() == 1 && Boolean.TRUE.equals(w2.bools.get("on")), "master on touches only on");
        check(w2.doublePowerCalls == 0, "master on does not touch DoublePower");

        // Circle off clears circle/vtouch/pill and disables DoublePower (leaves on/mic alone)
        FakeWriter w3 = new FakeWriter();
        w3.bools.put("on", true);
        w3.bools.put("mic", true);
        w3.bools.put("circle", true);
        w3.bools.put("vtouch", true);
        w3.bools.put("pill", true);
        w3.doublePower = true;
        BridgeCascade.setCircle(w3, false);
        check(!w3.bools.get("circle") && !w3.bools.get("vtouch") && !w3.bools.get("pill"), "circle off clears circle subs");
        check(!w3.doublePower && w3.doublePowerCalls == 1, "circle off disables DoublePower");
        check(w3.bools.get("on") && w3.bools.get("mic"), "circle off keeps bridge on/mic");

        // Circle on touches ONLY circle=true and never revives pill/vtouch/DoublePower
        FakeWriter w4 = new FakeWriter();
        BridgeCascade.setCircle(w4, true);
        check(w4.bools.size() == 1 && Boolean.TRUE.equals(w4.bools.get("circle")), "circle on touches only circle");
        check(w4.doublePowerCalls == 0, "circle on does not touch DoublePower");

        // Vtouch mismatch clears vtClass/vtVersion/vtouch=false
        FakeWriter w5 = new FakeWriter();
        BridgeCascade.clearVtouchMismatch(w5);
        check(w5.removed.contains("vtClass") && w5.removed.contains("vtVersion") && Boolean.FALSE.equals(w5.bools.get("vtouch")), "vtouch mismatch cleanup");

        System.out.println("BridgeCascadeTest: " + checks + " checks passed");
    }
}
