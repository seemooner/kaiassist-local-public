package io.github.seemooner.kaiassistlocal;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class SignerPolicyTest {
    private static final String PKG = "com.example.target";
    private static final String OTHER = "com.example.other";
    private static final String A = "aB".repeat(32);
    private static final String B = "cD".repeat(32);
    private static final String C = "eF".repeat(32);
    private static int checks;

    private static void check(boolean expected, String pkg, Map<String, Set<String>> pins, Set<String> current) {
        assert SignerPolicy.trusted(pkg, pins, current) == expected : "case " + (checks + 1);
        checks++;
    }

    public static void main(String[] args) {
        if (!SignerPolicyTest.class.desiredAssertionStatus()) throw new IllegalStateException("Run with -ea");
        Map<String, Set<String>> pins = Map.of(PKG, Set.of(A, B), OTHER, Set.of(C));
        check(true, PKG, pins, Set.of(A));
        check(true, PKG, pins, Set.of(A, B));
        check(true, PKG, pins, Set.of("Ab".repeat(32), "cd".repeat(32)));
        check(true, PKG, pins, Set.of(A, "ab".repeat(32)));
        check(true, OTHER, pins, Set.of(C));
        check(false, PKG, pins, Set.of(A, C));
        check(false, PKG, pins, Set.of(C));
        check(false, OTHER, pins, Set.of(A));
        for (String pkg : new String[]{null, "", " ", PKG + " ", " " + PKG, "COM.EXAMPLE.TARGET", PKG + ".child"}) {
            check(false, pkg, pins, Set.of(A));
        }
        check(false, PKG, null, Set.of(A));
        check(false, PKG, Map.of(), Set.of(A));
        check(false, PKG, Map.of(PKG, Set.of()), Set.of(A));
        Map<String, Set<String>> missingPins = new HashMap<>();
        missingPins.put(PKG, null);
        check(false, PKG, missingPins, Set.of(A));
        check(false, PKG, pins, null);
        check(false, PKG, pins, Set.of());
        Set<String> withNull = new HashSet<>(Set.of(A));
        withNull.add(null);
        check(false, PKG, pins, withNull);
        check(false, PKG, Map.of(PKG, withNull), Set.of(A));
        check(true, PKG, Map.of(PKG, Set.of(A), OTHER, withNull), Set.of(A));
        for (String bad : new String[]{"", A.substring(1), A + "0", A + "\n", " " + A,
                "Ｇ" + A.substring(1), "\uFF41" + A.substring(1), "g" + A.substring(1), ":" + A.substring(1)}) {
            check(false, PKG, pins, Set.of(bad));
            check(false, PKG, Map.of(PKG, Set.of(A, bad)), Set.of(A));
        }
        Map<String, Set<String>> folded = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        folded.put(PKG, Set.of(A));
        check(true, PKG, folded, Set.of(A));
        check(false, "COM.EXAMPLE.TARGET", folded, Set.of(A));
        System.out.println("SignerPolicy tests passed: " + checks + " checks");
    }
}
