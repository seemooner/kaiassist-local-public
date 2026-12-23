package io.github.seemooner.kaiassistlocal;

import java.util.concurrent.*;

public final class AssistantActionsContractTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        for (boolean voice : new boolean[]{false, true}) {
            long wait = voice ? 3000 : 2000;
            for (boolean next : new boolean[]{false, true}) {
                AssistantActions a = new AssistantActions();
                check(false, call(a, voice, -1, true));
                check(false, call(a, voice, 99, false));
                check(true, call(a, voice, 0, true));
                check(false, call(a, next, wait - 1, true));
                check(false, call(a, next, wait, false));
                check(true, call(a, next, wait, true));

                a = new AssistantActions();
                long start = Long.MAX_VALUE - wait;
                check(false, call(a, voice, Long.MIN_VALUE, true));
                check(true, call(a, voice, start, true));
                check(false, call(a, next, start - 1, true));
                check(false, call(a, next, Long.MAX_VALUE - 1, true));
                check(true, call(a, next, Long.MAX_VALUE, true));
                check(false, call(a, voice, Long.MAX_VALUE, true));
                check(false, call(a, next, Long.MIN_VALUE, true));
            }
        }
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 32; round++) {
                AssistantActions a = new AssistantActions();
                CyclicBarrier gate = new CyclicBarrier(2);
                Future<Boolean> v = pool.submit(() -> {
                    gate.await(10, TimeUnit.SECONDS);
                    return a.voice(100, true);
                });
                Future<Boolean> c = pool.submit(() -> {
                    gate.await(10, TimeUnit.SECONDS);
                    return a.circle(100, true);
                });
                boolean voiceWon = v.get(15, TimeUnit.SECONDS);
                boolean circleWon = c.get(15, TimeUnit.SECONDS);
                check(true, voiceWon ^ circleWon);
                // No completion is reported: admission reserves the interval even without a result.
                long edge = voiceWon ? 3100 : 2100;
                check(false, call(a, !voiceWon, edge - 1, true));
                check(true, call(a, !voiceWon, edge, true));
            }
        } finally {
            pool.shutdownNow();
        }
        System.out.println("AssistantActionsContractTest: " + checks + " assertions passed");
    }

    private static boolean call(AssistantActions a, boolean voice, long now, boolean allowed) {
        return voice ? a.voice(now, allowed) : a.circle(now, allowed);
    }

    private static void check(boolean expected, boolean actual) {
        checks++;
        if (expected != actual) {
            throw new AssertionError("Assertion " + checks + ": expected " + expected + ", got " + actual);
        }
    }
}
