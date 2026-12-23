package io.github.seemooner.kaiassistlocal;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public final class ProxyStartContractTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        combinations();
        cooldown();
        limits();
        contention();
        System.out.println("ProxyStartContractTest: " + checks + " checks passed");
    }

    private static void combinations() {
        for (int mask = 0; mask < 64; mask++) {
            ProxyStartPolicy policy = new ProxyStartPolicy();
            boolean eligible = mask == 47;
            expect(eligible, claim(policy, 0, mask), "first request mask " + mask);
            expect(false, claim(policy, 0, 0), "all gates false");
            expect(!eligible, claim(policy, 0, 47), "denied gate must not claim budget: " + mask);
            // At an elapsed boundary, each blocked input must leave the clock unchanged.
            expect(eligible, claim(policy, 30_000, mask), "elapsed request mask " + mask);
            expect(!eligible, claim(policy, 30_000, 47), "denied gate must not refresh budget: " + mask);
        }
    }

    private static boolean claim(ProxyStartPolicy policy, long time, int mask) {
        return policy.claim(time, (mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0,
                (mask & 8) != 0, (mask & 16) != 0, (mask & 32) != 0);
    }

    private static void cooldown() {
        ProxyStartPolicy policy = new ProxyStartPolicy();
        expect(true, claim(policy, 100, 47), "first eligible request");
        expect(false, claim(policy, 100, 47), "duplicate");
        expect(false, claim(policy, 101, 47), "burst");
        expect(false, claim(policy, 99, 47), "rollback");
        expect(false, claim(policy, 30_099, 47), "29,999 ms");
        expect(true, claim(policy, 30_100, 47), "30,000 ms since first success");
        expect(false, claim(policy, 100, 47), "rollback after second success");
        expect(false, claim(policy, 60_099, 47), "second 29,999 ms boundary");
        expect(true, claim(policy, 60_100, 47), "second 30,000 ms boundary");
    }

    private static void limits() {
        ProxyStartPolicy policy = new ProxyStartPolicy();
        expect(false, claim(policy, Long.MIN_VALUE, 47), "minimum signed timestamp");
        expect(false, claim(policy, -1, 47), "negative timestamp");
        expect(true, claim(policy, 0, 47), "zero after invalid input");
        expect(true, claim(policy, Long.MAX_VALUE, 47), "huge elapsed interval");
        expect(false, claim(policy, 0, 47), "rollback from maximum");
        expect(false, claim(policy, Long.MAX_VALUE, 47), "no next representable budget");

        ProxyStartPolicy tail = new ProxyStartPolicy();
        expect(true, claim(tail, Long.MAX_VALUE - 30_000, 47), "first near maximum");
        expect(false, claim(tail, Long.MAX_VALUE - 1, 47), "near maximum minus one");
        expect(true, claim(tail, Long.MAX_VALUE, 47), "exact boundary at maximum");
    }

    private static void contention() throws Exception {
        int workers = 12;
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        try {
            ProxyStartPolicy policy = new ProxyStartPolicy();
            for (int round = 0; round < 8; round++) {
                long now = round * 30_000L;
                CountDownLatch ready = new CountDownLatch(workers);
                CountDownLatch start = new CountDownLatch(1);
                List<Future<Boolean>> claims = new ArrayList<>();
                for (int i = 0; i < workers; i++) {
                    claims.add(pool.submit(() -> {
                        ready.countDown();
                        if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("start timed out");
                        return claim(policy, now, 47);
                    }));
                }
                if (!ready.await(10, TimeUnit.SECONDS)) throw new AssertionError("workers timed out");
                start.countDown();
                int accepted = 0;
                for (Future<Boolean> result : claims) if (result.get(10, TimeUnit.SECONDS)) accepted++;
                expect(true, accepted == 1, "exactly one concurrent claim in round " + round + "; got " + accepted);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static void expect(boolean expected, boolean actual, String label) {
        checks++;
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}
