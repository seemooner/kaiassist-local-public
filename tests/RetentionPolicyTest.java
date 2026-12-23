package io.github.seemooner.kaiassistlocal;

import java.util.Arrays;

public final class RetentionPolicyTest {
    private static final long WEEK = 604_800_000L;
    private static final int LIMIT = 1_048_576;
    private static int checks;

    public static void main(String[] args) {
        mask(0, new long[0], new int[0]);
        mask(0, new long[] {0}, new int[] {1}, true);
        mask(WEEK + 1, new long[] {0, 1, 2, WEEK + 1, WEEK + 2, -1},
                new int[] {1, 1, 1, 1, 1, 1}, false, false, true, true, false, false);
        mask(10, new long[] {10, 11, 5}, new int[] {1, 1, 1}, true, false, true);
        mask(Long.MAX_VALUE, new long[] {Long.MIN_VALUE, 0, Long.MAX_VALUE - WEEK,
                Long.MAX_VALUE - WEEK + 1, Long.MAX_VALUE},
                new int[] {1, 1, 1, 1, 1}, false, false, false, true, true);
        mask(4, new long[] {4, 4, 4, 4, 4, 4},
                new int[] {Integer.MIN_VALUE, -1, 0, LIMIT + 1, Integer.MAX_VALUE, LIMIT},
                false, false, false, false, false, true);
        mask(4, new long[] {4, 4, 4}, new int[] {1, 1, LIMIT - 1}, false, true, true);
        mask(4, new long[] {4, 4, 4}, new int[] {1, LIMIT, LIMIT - 1}, false, false, true);
        mask(4, new long[] {4, 4, 5, 4, 4},
                new int[] {1, Integer.MAX_VALUE, LIMIT, 0, LIMIT - 1},
                true, false, false, false, true);
        mask(8, new long[] {8, 7, 6}, new int[] {1, 1, LIMIT}, false, false, true);
        rejects(() -> RetentionPolicy.keep(-1, new long[0], new int[0]));
        rejects(() -> RetentionPolicy.keep(0, null, new int[0]));
        rejects(() -> RetentionPolicy.keep(0, new long[0], null));
        rejects(() -> RetentionPolicy.keep(0, null, null));
        rejects(() -> RetentionPolicy.keep(0, new long[1], new int[0]));
        rejects(() -> RetentionPolicy.keep(0, new long[0], new int[1]));
        System.out.println("RetentionPolicyTest: " + checks + " checks passed");
    }

    private static void mask(long now, long[] times, int[] sizes, boolean... expected) {
        long[] originalTimes = times.clone();
        int[] originalSizes = sizes.clone();
        boolean[] actual = RetentionPolicy.keep(now, times, sizes);
        check(Arrays.equals(expected, actual), "expected " + Arrays.toString(expected)
                + ", got " + Arrays.toString(actual));
        check(Arrays.equals(originalTimes, times), "timestamps changed");
        check(Arrays.equals(originalSizes, sizes), "sizes changed");
    }

    private static void rejects(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            checks++;
            return;
        }
        throw new AssertionError("invalid input accepted");
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
