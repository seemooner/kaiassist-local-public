package io.github.seemooner.kaiassistlocal;

import java.util.Set;

/** Synthetic snapshots and monotonic times, not Android callbacks. */
public final class D19WindowTest {
    private static final String APP = "com.example.notes";
    private static final String OTHER = "com.example.reader";
    private static final String BLOCKED = "com.example.bank";
    private static final String VIVO = "com.vivo.ai.copilot";
    private static final String GOOGLE = "com.google.android.googlequicksearchbox";
    private static final long DOWN = 2000;
    private static int checks;

    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        checks++;
    }

    private static WindowGuard empty() {
        return new WindowGuard(Set.of(BLOCKED));
    }

    private static WindowGuard one(int id, String pkg) {
        WindowGuard g = empty();
        g.add(id, pkg);
        return g;
    }

    private static WindowGuard source() {
        return one(7, APP);
    }

    private static WindowGuard extra(int id, String pkg) {
        WindowGuard g = source();
        g.add(id, pkg);
        return g;
    }

    private static PillHold pressed() {
        PillHold hold = new PillHold();
        hold.down(DOWN, 0, 0, 5);
        return hold;
    }

    // Model only the snapshot gate, assuming the overlay is visible throughout.
    private static boolean poll(PillHold hold, long elapsed, WindowGuard start, WindowGuard now) {
        return hold.poll(DOWN + elapsed, now.safeForPill() && now.sameSource(start));
    }

    private static void row(String label, WindowGuard now, boolean safe, boolean single,
                            boolean pill, boolean same) {
        WindowGuard start = source();
        check(now.safe() == safe, label + ": safe");
        check(now.singleSource() == single, label + ": single");
        check(now.safeForPill() == pill, label + ": pill");
        check(now.sameSource(start) == same, label + ": identity");

        PillHold hold = pressed();
        check(poll(hold, 550, start, now) == (pill && same), label + ": decision");
        check(!poll(hold, 600, start, source()), label + ": no replay");
        if (!pill || !same) {
            PillHold early = pressed();
            check(!poll(early, 300, start, now), label + ": observed denial");
            check(!poll(early, 550, start, source()), label + ": restored without new down");
        }
    }

    private static void boundary(long elapsed, boolean expected) {
        PillHold hold = pressed();
        check(poll(hold, elapsed, source(), source()) == expected, "first poll: " + elapsed);
        check(!poll(hold, elapsed, source(), source()), "repeat: " + elapsed);
    }

    public static void main(String[] args) {
        row("empty", empty(), false, false, false, false);
        row("Vivo alone", one(9, VIVO), false, false, false, false);
        row("source", source(), true, true, true, true);
        row("Vivo over source", extra(9, VIVO), true, true, false, true);
        row("new id", one(8, APP), true, true, true, false);
        row("new package", one(7, OTHER), true, true, true, false);
        row("duplicate", extra(7, APP), false, false, false, false);
        row("conflicting id", extra(7, OTHER), false, false, false, false);
        row("two windows same app", extra(8, APP), true, false, false, false);
        row("two apps", extra(8, OTHER), true, false, false, false);
        row("blocked", one(7, BLOCKED), false, false, false, false);
        row("blocked alongside source", extra(8, BLOCKED), false, false, false, false);
        row("Google alone", one(9, GOOGLE), false, false, false, false);
        row("Google over source", extra(9, GOOGLE), true, true, false, true);
        row("Gemini over source", extra(9, "com.google.android.apps.bard"), true, true, false, true);

        boundary(500, true);
        boundary(1000, true);
        boundary(1001, false);
        PillHold hold = pressed();
        hold.move(DOWN + 100, 3, 4, 1);
        check(!hold.poll(DOWN + 499, true), "too early");
        check(hold.poll(DOWN + 500, true), "exact slop");
        check(!hold.poll(DOWN + 501, true), "one shot");

        hold = pressed();
        hold.move(DOWN + 100, 4, 4, 1);
        hold.move(DOWN + 200, 0, 0, 1);
        check(!hold.poll(DOWN + 550, true), "return after excess movement");

        hold = pressed();
        hold.cancel();
        check(!hold.poll(DOWN + 550, true), "explicit cancel");
        hold.down(DOWN + 600, 0, 0, 5);
        check(!hold.poll(DOWN + 1099, true), "new timer");
        check(hold.poll(DOWN + 1100, true), "repress");
        check(!hold.poll(DOWN + 1150, true), "repress one shot");
        System.out.println("D19WindowTest: " + checks + " checks passed");
    }
}
