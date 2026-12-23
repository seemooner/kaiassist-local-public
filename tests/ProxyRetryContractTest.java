package io.github.seemooner.kaiassistlocal;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

public final class ProxyRetryContractTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        evidenceWindow();
        cooldown();
        staleCallbacks();
        gates();
        contention();
        System.out.println("ProxyRetryContractTest: " + checks + " assertions passed");
    }

    private static boolean claim(ProxyStartPolicy p, long now) {
        return p.claim(now, true, true, true, true, false, true);
    }

    private static ProxyStartPolicy started(long issued) {
        ProxyStartPolicy p = new ProxyStartPolicy();
        expect(true, claim(p, issued), "initial claim at " + issued);
        return p;
    }

    private static void evidenceWindow() {
        for (long delta : new long[]{-1, 0, 1, 7499, 7500, 7501, 7999}) {
            ProxyStartPolicy p = started(100);
            p.observed(100, 100 + delta);
            boolean valid = delta == 1 || delta == 7499 || delta == 7500;
            expect(valid, claim(p, 8100), "evidence delta " + delta);
            expect(false, claim(p, 30099), "second attempt delta " + delta);
            expect(!valid, claim(p, 30100), "original deadline delta " + delta);
        }
        ProxyStartPolicy noEvidence = started(0);
        expect(false, claim(noEvidence, 8000), "no evidence");
        expect(false, claim(noEvidence, 29999), "normal cooldown");
        expect(true, claim(noEvidence, 30000), "normal release");
        ProxyStartPolicy tail = started(Long.MAX_VALUE - 8000);
        tail.observed(Long.MAX_VALUE - 8000, Long.MAX_VALUE - 500);
        expect(false, claim(tail, Long.MIN_VALUE), "signed clock wrap");
        expect(false, claim(tail, Long.MAX_VALUE - 1), "near maximum");
        expect(true, claim(tail, Long.MAX_VALUE), "early at maximum");
    }

    private static void cooldown() {
        ProxyStartPolicy p = started(100);
        p.observed(100, 101);
        p.observed(100, 101);
        expect(false, claim(p, 99), "rollback");
        expect(false, claim(p, 8099), "7999 ms");
        expect(true, claim(p, 8100), "8000 ms");
        p.observed(8100, 8101);
        expect(false, claim(p, 16100), "no consecutive early starts");
        p.invalidate();
        expect(false, claim(p, 38099), "invalidate preserves early cooldown");
        expect(true, claim(p, 38100), "30000 ms after early start");
        expect(false, claim(p, 46100), "old evidence consumed");
        ProxyStartPolicy late = started(0);
        late.observed(0, 1);
        expect(true, claim(late, 29999), "last early tick");
        late.observed(29999, 30000);
        expect(false, claim(late, 59998), "late early cooldown");
        expect(true, claim(late, 59999), "late early deadline");
        ProxyStartPolicy normal = started(0);
        normal.observed(0, 7500);
        expect(true, claim(normal, 30000), "normal despite evidence");
        normal.observed(30000, 30001);
        expect(true, claim(normal, 38000), "normal restores early eligibility");
    }

    private static void staleCallbacks() {
        ProxyStartPolicy p = started(100);
        p.observed(100, 101);
        p.invalidate();
        expect(false, claim(p, 8100), "revoked evidence");
        expect(true, claim(p, 30100), "after revocation");
        p.observed(100, 30101);
        p.observed(100, 102);
        p.observed(30101, 30102);
        expect(false, claim(p, 38100), "stale and future issue keys");
        expect(true, claim(p, 60100), "next session");
        p.observed(60100, 60101);
        p.observed(30100, 60102);
        expect(true, claim(p, 68100), "fresh evidence survives stale callback");

        ProxyStartPolicy revoked = started(0);
        revoked.invalidate();
        revoked.invalidate();
        revoked.observed(0, 1);
        expect(false, claim(revoked, 8000), "late callback after invalidate");
        expect(false, claim(revoked, 29999), "invalidate keeps normal deadline");
        expect(true, claim(revoked, 30000), "normal claim after invalidate");
        revoked.observed(30000, 30001);
        expect(true, claim(revoked, 38000), "fresh callback after invalidate");
    }

    private static void gates() {
        for (int mask = 0; mask < 64; mask++) {
            ProxyStartPolicy p = started(0);
            p.observed(0, 1);
            boolean accepted = p.claim(8000, (mask & 1) != 0, (mask & 2) != 0,
                    (mask & 4) != 0, (mask & 8) != 0, (mask & 16) != 0, (mask & 32) != 0);
            expect(mask == 47, accepted, "early gates " + mask);
            expect(mask != 47, claim(p, 8000), "budget after gates " + mask);
            expect(false, claim(p, 37999), "early cooldown mask " + mask);
            expect(true, claim(p, 38000), "normal deadline mask " + mask);
        }
    }

    private static void contention() throws Exception {
        int workers = 8;
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        try {
            for (int round = 0; round < 8; round++) {
                ProxyStartPolicy p = started(0);
                p.observed(0, 7500);
                CyclicBarrier gate = new CyclicBarrier(workers);
                List<Future<Boolean>> results = new ArrayList<>();
                for (int i = 0; i < workers; i++) {
                    results.add(pool.submit(() -> {
                        gate.await(10, TimeUnit.SECONDS);
                        return claim(p, 8000);
                    }));
                }
                int wins = 0;
                for (Future<Boolean> result : results) if (result.get(15, TimeUnit.SECONDS)) wins++;
                expect(true, wins == 1, "round " + round + " winners=" + wins);
                p.observed(8000, 8001);
                expect(false, claim(p, 37999), "concurrent winner cooldown");
                expect(true, claim(p, 38000), "concurrent winner deadline");
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static void expect(boolean expected, boolean actual, String label) {
        checks++;
        if (expected != actual) throw new AssertionError(label + ": expected " + expected + ", got " + actual);
    }
}
