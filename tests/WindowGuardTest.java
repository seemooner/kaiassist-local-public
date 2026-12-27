package io.github.seemooner.kaiassistlocal;

import java.util.Set;

public class WindowGuardTest {
    private static WindowGuard snapshot(String... packages) {
        WindowGuard g = new WindowGuard(Set.of("com.bank.app","com.google.android.googlequicksearchbox"));
        for (int i=0;i<packages.length;i++) g.add(i, packages[i]);
        return g;
    }
    public static void main(String[] args) {
        String safe = "com.example.app";
        String overlay = "com.vivo.ai.copilot";
        assert !snapshot().safe();
        WindowGuard noList = new WindowGuard(Set.of());
        noList.add(3,"com.vivo.vtouch");
        assert !noList.safe();
        noList.add(5,safe);
        assert noList.safe();
        noList.add(6,null);
        assert !noList.safe();
        assert !snapshot(safe,"com.vivo.vtouch").sameSource(snapshot("com.example.changed","com.vivo.vtouch"));
        assert !snapshot(overlay).safe();
        assert !snapshot(safe,null).safe();
        assert !snapshot(safe,"bad").safe();
        assert !snapshot(safe,"com.bank.app").safe();
        assert !snapshot(safe,"com.google.android.googlequicksearchbox").safe();
        assert !snapshot(safe,"a.".repeat(5000)+"b").safe();
        WindowGuard start = snapshot(safe,overlay);
        assert start.safe();
        assert !start.safeForPill();
        assert snapshot(safe).safeForPill();
        assert !snapshot(safe,"com.other.app").safeForPill();
        assert !snapshot(safe,"com.google.android.apps.bard").safeForPill();
        assert !snapshot("com.bank.app").safeForPill();
        assert !snapshot().safeForPill();
        assert snapshot(safe,"com.google.android.apps.bard").sameSource(start);
        assert !snapshot("com.other.app",overlay).sameSource(start);
        assert !snapshot(overlay,safe).sameSource(start);
        assert !snapshot(safe,"com.bank.app").sameSource(start);
        assert !snapshot(safe).sameSource(null);
        assert snapshot().blocksOverlay("com.bank.app");
        assert !snapshot().blocksOverlay("com.example.app");
        assert !snapshot().blocksOverlay("android");
        assert !snapshot().blocksOverlay(null);
        assert !noList.blocksOverlay("com.bank.app");
        assert !snapshot().blockedDetected();
        assert !snapshot(safe).blockedDetected();
        assert !snapshot(safe, overlay).blockedDetected();
        assert !snapshot(safe, null).blockedDetected();
        assert !snapshot(safe, "bad").blockedDetected();
        assert snapshot(safe, "com.bank.app").blockedDetected();
        assert !noList.blockedDetected();
        System.out.println("WindowGuard checks passed");
    }
}
