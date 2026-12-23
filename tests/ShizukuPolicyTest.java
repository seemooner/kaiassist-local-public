package io.github.seemooner.kaiassistlocal;

import io.github.seemooner.kaiassistlocal.ShizukuPolicy.State;

public final class ShizukuPolicyTest {
    private static boolean bit(int value, int mask) {
        return (value & mask) != 0;
    }

    public static void main(String[] args) {
        if (!ShizukuPolicyTest.class.desiredAssertionStatus()) throw new IllegalStateException("Run with -ea");
        State u = State.UNAVAILABLE, s = State.STOPPED, d = State.DENIED;
        State q = State.REQUESTABLE, r = State.READY;
        State[] expected = {u, u, u, u, u, u, u, u, s, s, s, s, d, q, r, r};
        int checks = 0;
        for (int i = 0; i < expected.length; i++) {
            State actual = ShizukuPolicy.resolve(bit(i, 8), bit(i, 4), bit(i, 2), bit(i, 1));
            assert actual == expected[i] : "resolve mask " + i + ": " + actual;
            checks++;
        }
        for (State state : new State[]{u, s, d, q, r, null}) {
            for (int i = 0; i < 4; i++) {
                boolean actual = ShizukuPolicy.shouldRequest(state, bit(i, 2), bit(i, 1));
                assert actual == (state == q && i == 2) : "request " + state + " mask " + i;
                checks++;
            }
        }
        System.out.println("ShizukuPolicy tests passed: " + checks + " checks");
    }
}
