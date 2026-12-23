package io.github.seemooner.kaiassistlocal;

public final class PhotoAccessTest {
    private static int checks;

    private static void check(boolean cond, String label) {
        checks++;
        if (!cond) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        long born = 100L;
        check(!PhotoAccess.alive(born, 99L), "clock before born rejected");
        check(PhotoAccess.alive(born, 100L), "alive at birth");
        check(PhotoAccess.alive(born, 120099L), "alive at TTL-1");
        check(!PhotoAccess.alive(born, 120100L), "expired at TTL");
        check(!PhotoAccess.alive(-1L, 0L), "negative born rejected");
        check(!PhotoAccess.alive(0L, -1L), "negative now rejected");
        check(PhotoAccess.alive(0L, 0L), "zero birth alive at zero");
        check(!PhotoAccess.alive(-10L, Long.MAX_VALUE), "negative born with MAX_VALUE rejected");
        check(PhotoAccess.alive(Long.MAX_VALUE - 10L, Long.MAX_VALUE), "high timestamp alive without overflow");

        check(PhotoAccess.allowMode("r"), "read-only mode allowed");
        for (String bad : new String[]{"rw", "w", "wa", "rwt", "", null, "R", " r"}) {
            check(!PhotoAccess.allowMode(bad), "non-readonly mode rejected: " + bad);
        }

        check(PhotoAccess.allowed(true, true, born, 1000L, true, false, false), "self uid allowed");
        check(PhotoAccess.allowed(true, true, born, 1000L, false, true, false), "trusted gemini allowed");
        check(PhotoAccess.allowed(true, true, born, 1000L, false, false, true), "trusted google allowed");
        check(PhotoAccess.allowed(true, true, born, 1000L, false, true, true), "both trusted allowed");
        check(!PhotoAccess.allowed(true, true, born, 1000L, false, false, false), "untrusted caller rejected");
        check(!PhotoAccess.allowed(false, true, born, 1000L, true, true, true), "uri mismatch rejected");
        check(!PhotoAccess.allowed(true, false, born, 1000L, true, true, true), "inactive snapshot rejected");
        check(!PhotoAccess.allowed(true, true, born, 120100L, true, true, true), "expired snapshot rejected");
        check(!PhotoAccess.allowed(true, true, born, 99L, true, true, true), "clock rollback rejected");
        check(!PhotoAccess.allowed(true, true, -1L, 0L, true, true, true), "negative born in allowed rejected");

        System.out.println("PhotoAccess tests passed: " + checks + " checks");
    }
}
