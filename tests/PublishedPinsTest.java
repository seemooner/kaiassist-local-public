package io.github.seemooner.kaiassistlocal;

import java.util.Set;

public class PublishedPinsTest {
    public static void main(String[] args) {
        assert PublishedPins.ALL.size() == 4;
        int count = 0;
        for (var entry : PublishedPins.ALL.entrySet()) {
            for (String pin : entry.getValue()) {
                assert SignerPolicy.trusted(entry.getKey(),PublishedPins.ALL,Set.of(pin));
                assert !SignerPolicy.trusted(entry.getKey(),PublishedPins.ALL,Set.of(pin,"0".repeat(64)));
                count++;
            }
        }
        assert count == 8;
        assert !SignerPolicy.trusted("com.openai.chatgpt",PublishedPins.ALL,
                PublishedPins.ALL.get("com.google.android.apps.bard"));
        System.out.println("Published certificates validated: " + count);
    }
}
