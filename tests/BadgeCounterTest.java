package io.github.seemooner.kaiassistlocal;

public final class BadgeCounterTest {
    private static final String A = "com.example.app";
    private static final String B = "org.example.app";
    private static int checks;

    private static void expect(BadgeCounter counter, String pkg, int expected) {
        int actual = counter.count(pkg);
        assert actual == expected : "case " + (checks + 1) + ": expected " + expected + ", got " + actual;
        checks++;
    }

    public static void main(String[] args) {
        if (!BadgeCounterTest.class.desiredAssertionStatus()) throw new IllegalStateException("Run with -ea");
        BadgeCounter counter = new BadgeCounter();
        expect(counter, A, 0);
        counter.update("key", A, true);
        counter.update("key", A, true);
        expect(counter, A, 1);
        counter.update("Key", A, true);
        counter.update(" key ", A, true);
        expect(counter, A, 3);
        counter.update("key", B, true);
        expect(counter, A, 2);
        expect(counter, B, 1);
        expect(counter, "ORG.example.app", 0);
        for (String key : new String[]{null, "", " \t", "\u2003"}) {
            counter.update(key, B, true);
            expect(counter, B, 1);
            counter.update(key, A, false);
            counter.remove(key);
            expect(counter, A, 2);
            expect(counter, B, 1);
        }
        counter.update("key", A, false);
        expect(counter, B, 0);
        expect(counter, A, 2);
        for (String bad : new String[]{null, "", " ", "android", "com..test", " com.example.app", "com.1test", "a." + "b".repeat(254)}) {
            counter.update("key", B, true);
            counter.update("key", bad, true);
            expect(counter, B, 0);
            expect(counter, bad, 0);
        }
        String max = "a." + "b".repeat(253);
        counter.update("max", max, true);
        expect(counter, max, 1);
        counter.remove("missing");
        expect(counter, A, 2);
        counter.remove("Key");
        counter.remove("Key");
        expect(counter, A, 1);
        counter.remove("key");
        expect(counter, A, 1);
        counter.remove(" key ");
        expect(counter, A, 0);
        counter.update("fresh", A, true);
        counter.clear();
        counter.clear();
        expect(counter, A, 0);
        expect(counter, max, 0);
        counter.update("fresh", B, true);
        expect(counter, B, 1);
        System.out.println("BadgeCounter tests passed: " + checks + " checks");
    }
}
