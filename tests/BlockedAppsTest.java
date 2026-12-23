package io.github.seemooner.kaiassistlocal;

import java.util.Set;
import java.util.TreeSet;

public final class BlockedAppsTest {
    private static int checks;

    private static void check(boolean expected, Set<String> configured, String foreground) {
        assert BlockedApps.blocks(configured, foreground) == expected : "case " + (checks + 1);
        checks++;
    }

    public static void main(String[] args) {
        if (!BlockedAppsTest.class.desiredAssertionStatus()) throw new IllegalStateException("Run with -ea");
        for (String unknown : new String[]{null, "", " \t", "invalid", "com.example.app"}) {
            check(false, null, unknown);
            check(false, Set.of(), unknown);
        }
        Set<String> enabled = Set.of("com.example.app", "com.Example2.app_42", "org.example.*");
        for (String invalid : new String[]{null, "", " \t", "android", ".com.example", "com.example.",
                "com..example", "com.1example", "com._example", "com.ex-ample", "com.例", " com.example.app",
                "com.example.app ", "com.example.app\n", "com.example.*", "com/example/app"}) {
            check(true, enabled, invalid);
        }
        check(true, enabled, "com.example.app");
        check(true, enabled, "com.Example2.app_42");
        for (String other : new String[]{"com.example", "com.example.app2", "com.example.app.child",
                "other.com.example.app", "com.example.App", "com.example2.app_42", "org.example.photo"}) {
            check(false, enabled, other);
        }
        Set<String> caseInsensitive = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        caseInsensitive.add("com.example.App");
        check(true, caseInsensitive, "com.example.App");
        check(false, caseInsensitive, "com.example.app");
        Set<String> withNull = new java.util.HashSet<>();
        withNull.add(null);
        check(false, withNull, "com.example.app");
        check(true, withNull, null);
        System.out.println("BlockedApps tests passed: " + checks + " checks");
    }
}
