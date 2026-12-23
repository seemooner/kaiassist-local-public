package io.github.seemooner.kaiassistlocal;

public final class ShareInputPolicyTest {
    private static final String SEND = "android.intent.action.SEND";
    private static final String PROVIDER = "com.android.providers.media.photopicker";
    private static final String APP = "io.github.seemooner.kaiassistlocal";
    private static int checks;

    private static void expect(boolean expected, String action, String scheme, String authority,
                               String mime, boolean grant, int count) {
        assert ShareInputPolicy.allow(action, scheme, authority, mime, grant, count) == expected
                : "Unexpected policy result at check " + (checks + 1);
        checks++;
    }

    public static void main(String[] args) {
        if (!ShareInputPolicyTest.class.desiredAssertionStatus()) throw new IllegalStateException("Run with -ea");
        for (String mime : new String[]{"image/png", "image/jpeg", "image/svg+xml", "image/vnd.example_photo", "IMAGE/PNG"}) {
            expect(true, SEND, "content", PROVIDER, mime, true, 1);
        }
        expect(true, SEND, "content", "org.example.photo_provider", "image/webp", true, 1);
        for (String action : new String[]{null, "", "android.intent.action.SEND_MULTIPLE", SEND + " "}) {
            expect(false, action, "content", PROVIDER, "image/png", true, 1);
        }
        for (String scheme : new String[]{null, "", "file", "https", "CONTENT", "content "}) {
            expect(false, SEND, scheme, PROVIDER, "image/png", true, 1);
        }
        for (String authority : new String[]{null, "", " ", "user@org.example", "10@org.example", "org.example%40x",
                "org.example:443", "org.example/path", "org.example\\other", "org.example?x", "org.example#x",
                "org.example;other", "org.example\n", "org..example", ".org.example", "org.example.", "örg.example",
                APP, APP + ".provider", APP.toUpperCase(java.util.Locale.ROOT) + ".provider"}) {
            expect(false, SEND, "content", authority, "image/png", true, 1);
        }
        for (String mime : new String[]{null, "", "image/", "image/*", "*/*", "image/p*ng", "image/png; charset=utf-8",
                " image/png", "image/png\n", "image/png/extra", "video/mp4", "application/octet-stream", "image/.png"}) {
            expect(false, SEND, "content", PROVIDER, mime, true, 1);
        }
        expect(false, SEND, "content", PROVIDER, "image/png", false, 1);
        for (int count : new int[]{-1, 0, 2, Integer.MAX_VALUE}) {
            expect(false, SEND, "content", PROVIDER, "image/png", true, count);
        }
        expect(false, SEND, "content", "a.".repeat(5000) + "z", "image/png", true, 1);
        System.out.println("ShareInputPolicy tests passed: " + checks + " checks");
    }
}
