package io.github.seemooner.kaiassistlocal;

import java.util.List;

public class GoogleRotationTest {
    public static void main(String[] args) {
        String g="com.google.android.googlequicksearchbox";
        String old=PublishedPins.ALL.get(g).iterator().next(), next="1".repeat(64);
        assert SignerPolicy.googleRotation(g,next,List.of(old,next));
        assert SignerPolicy.googleRotation(g,next.toUpperCase(java.util.Locale.ROOT),
                List.of(old.toUpperCase(java.util.Locale.ROOT),next));
        assert !SignerPolicy.googleRotation(g,next,
                List.of(old.toUpperCase(java.util.Locale.ROOT),old.toLowerCase(java.util.Locale.ROOT),next));
        assert !SignerPolicy.googleRotation(g,next,List.of(next,old));
        assert !SignerPolicy.googleRotation(g,next,List.of("2".repeat(64),next));
        assert !SignerPolicy.googleRotation(g,next,List.of(old,old,next));
        assert !SignerPolicy.googleRotation(g,next,List.of(old,"bad",next));
        assert !SignerPolicy.googleRotation(g,next,null);
        assert !SignerPolicy.googleRotation("com.google.android.apps.bard",next,List.of(old,next));
        System.out.println("Google signer lineage checks passed");
    }
}
