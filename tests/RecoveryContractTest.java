package io.github.seemooner.kaiassistlocal;

import static io.github.seemooner.kaiassistlocal.RecoveryPolicy.Boot.*;
import static io.github.seemooner.kaiassistlocal.RecoveryPolicy.Link.*;

public final class RecoveryContractTest {
    private static int checks;
    private static final boolean[] FLAGS = {false, true};

    public static void main(String[] args) {
        bootCases();
        linkCases();
        repeatedCalls();
        System.out.println("RecoveryContractTest: " + checks + " assertions passed");
    }

    private static void bootCases() {
        int[] invalid = {Integer.MIN_VALUE, -2, -1};
        int[] valid = {0, 1, Integer.MAX_VALUE - 1, Integer.MAX_VALUE};
        for (boolean resume : FLAGS) {
            for (int current : invalid) {
                for (int previous : invalid) boot(NONE, previous, current, resume);
                for (int previous : valid) boot(NONE, previous, current, resume);
            }
            for (int current : valid) {
                for (int previous : invalid) boot(RECORD, previous, current, resume);
                boot(NONE, current, current, resume);
            }
        }
        for (int i = 0; i < valid.length; i++) {
            for (int j = i + 1; j < valid.length; j++) {
                boot(PAUSE, valid[i], valid[j], false);
                boot(PAUSE, valid[j], valid[i], false);
                boot(RECORD, valid[i], valid[j], true);
                boot(RECORD, valid[j], valid[i], true);
            }
        }
    }

    private static void linkCases() {
        for (Boolean enabled : new Boolean[]{null, false, true}) {
            link(OFF, false, false, enabled);
            link(OFF, false, true, enabled);
            link(CONNECTED, true, true, enabled);
        }
        link(UNKNOWN, true, false, null);
        link(DISABLED, true, false, false);
        link(WAITING, true, false, true);
    }

    private static void repeatedCalls() {
        for (int i = 0; i < 4; i++) {
            boot(PAUSE, 1, 0, false);
            link(WAITING, true, false, true);
            boot(RECORD, 1, 0, true);
            link(OFF, false, true, null);
            boot(NONE, 1, 1, false);
            link(CONNECTED, true, true, false);
            boot(RECORD, -1, 0, false);
            link(UNKNOWN, true, false, null);
        }
    }

    private static void boot(RecoveryPolicy.Boot expected, int previous, int current, boolean resume) {
        check(expected, RecoveryPolicy.boot(previous, current, resume),
                "boot(" + previous + ", " + current + ", " + resume + ")");
    }

    private static void link(RecoveryPolicy.Link expected, boolean on, boolean connected, Boolean enabled) {
        check(expected, RecoveryPolicy.link(on, connected, enabled),
                "link(" + on + ", " + connected + ", " + enabled + ")");
    }

    private static void check(Enum<?> expected, Enum<?> actual, String input) {
        checks++;
        if (expected != actual) throw new AssertionError(input + ": expected " + expected + ", got " + actual);
    }
}
