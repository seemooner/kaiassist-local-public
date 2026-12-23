package io.github.seemooner.kaiassistlocal;

public final class PillHoldTest {
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        PillHold hold = new PillHold();
        check(!hold.poll(500, true), "idle");
        hold.down(10, 0, 0, 5);
        check(!hold.poll(509, true), "499 ms");
        check(hold.poll(510, true), "500 ms");
        check(!hold.poll(510, true), "repeat at same time");
        check(!hold.poll(800, true), "repeat later");
        hold.down(10, 0, 0, 5);
        check(hold.poll(1010, true), "1000 ms");
        hold.down(10, 0, 0, 5);
        check(!hold.poll(1011, true), "1001 ms timeout");
        check(!hold.poll(510, true), "timeout cannot recover");
        hold.down(0, 0, 0, 5);
        hold.move(500, 3, 4, 1);
        check(hold.poll(500, true), "Euclidean boundary");
        hold.down(0, 0, 0, 5);
        hold.move(100, 3, 4, 1);
        hold.move(101, 4, 4, 1);
        hold.move(102, 0, 0, 1);
        check(!hold.poll(500, true), "diagonal motion outside slop never recovers");
        hold.down(0, 1, 2, 0);
        hold.move(499, 1, 2, 1);
        check(hold.poll(500, true), "zero slop accepts no movement");
        hold.down(0, 0, 0, Float.MAX_VALUE);
        hold.move(499, Float.MAX_VALUE, 0, 1);
        check(hold.poll(500, true), "large finite boundary");
        hold.down(0, -Float.MAX_VALUE, 0, Float.MAX_VALUE);
        hold.move(499, Float.MAX_VALUE, 0, 1);
        check(!hold.poll(500, true), "large finite displacement exceeds slop");
        for (int pointers : new int[] {-1, 0, 2, 3}) {
            hold.down(0, 0, 0, 5);
            hold.move(100, 0, 0, pointers);
            hold.move(200, 0, 0, 1);
            check(!hold.poll(500, true), "invalid pointer count " + pointers);
        }
        hold.down(0, 0, 0, 5);
        hold.cancel();
        hold.cancel();
        check(!hold.poll(500, true), "up cancels");
        hold.down(0, 0, 0, 5);
        check(!hold.poll(100, false), "disallowed before threshold");
        check(!hold.poll(500, true), "eligibility cannot recover");
        hold.down(0, 0, 0, 5);
        check(!hold.poll(500, false), "disallowed at threshold");
        hold.down(0, 0, 0, 5);
        check(!hold.poll(200, true), "early poll remains pending");
        hold.move(199, 0, 0, 1);
        check(!hold.poll(500, true), "move regression relative to poll");
        hold.down(0, 0, 0, 5);
        hold.move(200, 0, 0, 1);
        check(!hold.poll(199, true), "poll regression relative to move");
        check(!hold.poll(500, true), "regression cannot recover");
        hold.down(0, 0, 0, 5);
        hold.move(-1, 0, 0, 1);
        check(!hold.poll(500, true), "negative move time");
        hold.down(0, 0, 0, 5);
        check(!hold.poll(-1, true), "negative poll time");
        check(!hold.poll(500, true), "negative poll cancels");
        hold.down(-1, 0, 0, 5);
        check(!hold.poll(500, true), "negative down time");
        for (float bad : new float[] {Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            hold.down(0, bad, 0, 5);
            check(!hold.poll(500, true), "nonfinite down x");
            hold.down(0, 0, bad, 5);
            check(!hold.poll(500, true), "nonfinite down y");
            hold.down(0, 0, 0, bad);
            check(!hold.poll(500, true), "nonfinite slop");
            hold.down(0, 0, 0, 5);
            hold.move(100, bad, 0, 1);
            check(!hold.poll(500, true), "nonfinite move x");
            hold.down(0, 0, 0, 5);
            hold.move(100, 0, bad, 1);
            check(!hold.poll(500, true), "nonfinite move y");
        }
        hold.down(0, 0, 0, 5);
        hold.down(100, 0, 0, -1);
        check(!hold.poll(500, true), "invalid down replaces valid session");
        hold.down(0, 0, 0, 5);
        hold.down(450, 10, 20, 1);
        check(!hold.poll(500, true), "new down resets start");
        hold.move(950, 10, 21, 1);
        check(hold.poll(950, true), "new down resets origin and slop");
        hold.down(Long.MAX_VALUE - 1000, 0, 0, 0);
        check(hold.poll(Long.MAX_VALUE, true), "long boundary without overflow");
        hold.down(0, 0, 0, 5);
        hold.move(1001, 0, 0, 1);
        check(!hold.poll(500, true), "late move cancels");
        System.out.println("PillHoldTest: " + checks + " checks passed");
    }
}
