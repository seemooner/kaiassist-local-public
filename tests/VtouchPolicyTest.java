package io.github.seemooner.kaiassistlocal;

import java.util.Set;
import java.util.TreeSet;

public final class VtouchPolicyTest {
    private static final String PKG = "com.vivo.vtouch";
    private static final String SAFE = PKG + ".mock.ExamplePanel";
    private static int checks;

    private static void check(boolean expected, String pkg, String cls, Set<String> confirmed,
                              boolean enabled, boolean unlocked, boolean blocked) {
        assert VtouchPolicy.allow(pkg, cls, confirmed, enabled, unlocked, blocked) == expected
                : "case " + (checks + 1);
        checks++;
    }

    public static void main(String[] args) {
        if (!VtouchPolicyTest.class.desiredAssertionStatus()) throw new IllegalStateException("Run with -ea");
        Set<String> confirmed = Set.of(SAFE);
        for (int flags = 0; flags < 8; flags++) {
            check(flags == 3, PKG, SAFE, confirmed, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0);
        }
        for (String pkg : new String[]{null, "", " " + PKG, PKG + ".mock", "com.vivo.Vtouch"}) {
            check(false, pkg, SAFE, confirmed, true, true, false);
        }
        check(false, PKG, null, confirmed, true, true, false);
        check(false, PKG, SAFE, null, true, true, false);
        check(false, PKG, SAFE, Set.of(), true, true, false);
        check(false, PKG, SAFE, Set.of(SAFE + "Other"), true, true, false);
        for (String cls : new String[]{"", PKG, PKG + "Other.Example", PKG + "..Example", PKG + ".Example.",
                PKG + ".1Example", PKG + ".路径", PKG + "/Example", SAFE + " ", SAFE + "\n", ".Example"}) {
            check(false, PKG, cls, Set.of(cls), true, true, false);
        }
        for (String suffix : new String[]{"CameraPanel", "BarcodePanel", "scanner.Detail", "QrCodeActivity",
                "PermissionDialog", "SettingsActivity", "SettingPanel", "TutorialPage", "Onboarding", "GuidePage"}) {
            String cls = PKG + ".mock." + suffix;
            check(false, PKG, cls, Set.of(cls), true, true, false);
        }
        Set<String> folded = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        folded.add(SAFE);
        check(true, PKG, SAFE, folded, true, true, false);
        check(false, PKG, PKG + ".mock.examplePanel", folded, true, true, false);
        String nested = SAFE + "$Inner";
        check(true, PKG, nested, Set.of(nested), true, true, false);
        System.out.println("VtouchPolicy tests passed: " + checks + " checks");
    }
}
