package io.github.seemooner.kaiassistlocal;

public final class D20DispatchTest {
    private static int checks;

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        checks++;
    }

    // Synthetic scheduler: each queued callback retains its own id and due time.
    private static final class Callback {
        final long id, due;
        Callback(LaunchTicket pending, long now) {
            id = pending.begin(now);
            due = now + 350;
        }
    }

    private static final class Fixture {
        final AssistantActions actions = new AssistantActions();
        final LaunchTicket pending = new LaunchTicket();
        int reservations, calls;

        boolean fire(Callback cb, long now) {
            return now >= cb.due && dispatch(cb, now, true, now, true, true);
        }

        // Entry after scheduling. Stable platform gates (e.g. unlocked) assumed true.
        boolean dispatch(Callback cb, long now, boolean allowed, long end,
                         boolean stillAllowed, boolean succeeds) {
            try {
                if (!pending.current(cb.id, now) || !actions.ready(now) || !allowed) return false;
                if (!actions.circle(now, true)) return false;
                reservations++;
                check(!actions.ready(end), "slot occupied at final check");
                // Do not require a free slot again: this callback already owns it.
                if (!pending.consume(cb.id, end, stillAllowed)) return false;
                calls++;
                return succeeds;
            } finally {
                // Match dev.16 CircleRequest cleanup, including early exits.
                pending.consume(cb.id, end, false);
            }
        }
    }

    private static void timing() {
        Fixture f = new Fixture();
        Callback cb = new Callback(f.pending, 1000);
        check(!f.fire(cb, 1349) && f.reservations == 0, "not due");
        check(f.fire(cb, 1350), "due");
        check(!f.pending.current(cb.id, 1350), "consumed");
        check(!f.fire(cb, 1350), "duplicate callback");
        check(!f.pending.consume(cb.id, 1351, true), "duplicate consume");
        check(f.calls == 1 && f.reservations == 1, "single call and reservation");

        f = new Fixture();
        cb = new Callback(f.pending, 1000);
        check(f.fire(cb, 1600) && f.calls == 1, "inclusive 600");
        f = new Fixture();
        cb = new Callback(f.pending, 1000);
        check(!f.fire(cb, 1601) && f.reservations == 0, "expired before reserve");
        f = new Fixture();
        cb = new Callback(f.pending, 1000);
        check(!f.dispatch(cb, 999, true, 999, true, true) && f.reservations == 0,
                "rollback before issue");
        check(!f.fire(cb, 1350), "rollback cannot replay");
        for (long end : new long[] {999, 1601}) {
            f = new Fixture();
            cb = new Callback(f.pending, 1000);
            check(!f.dispatch(cb, 1350, true, end, true, true), "invalid final time " + end);
            check(f.reservations == 1 && f.calls == 0, "invalid time after reserve");
            check(!f.pending.current(cb.id, 1500), "invalid final time burns ticket");
        }
    }

    private static void gates() {
        Fixture f = new Fixture();
        Callback cb = new Callback(f.pending, 0);
        f.pending.cancel();
        check(!f.fire(cb, 350) && f.reservations == 0, "cancelled");
        Callback old = new Callback(f.pending, 400);
        Callback newer = new Callback(f.pending, 410);
        check(!f.fire(old, 750) && f.reservations == 0, "superseded");
        check(!f.pending.consume(old.id, 750, true), "late stale consume");
        check(f.fire(newer, 760) && f.calls == 1, "replacement survives");

        f = new Fixture();
        cb = new Callback(f.pending, 0);
        check(!f.dispatch(cb, 350, false, 350, true, true), "withdrawn before reserve");
        check(f.reservations == 0 && !f.pending.current(cb.id, 350), "early exit burns ticket");
        check(!f.fire(cb, 351) && f.calls == 0, "regrant cannot replay early exit");
        f = new Fixture();
        cb = new Callback(f.pending, 0);
        check(!f.dispatch(cb, 350, true, 351, false, true), "withdrawn after reserve");
        check(f.calls == 0 && f.reservations == 1, "no unauthorized call");
        check(!f.pending.consume(cb.id, 352, true), "regrant cannot revive");
        check(!f.actions.voice(2349, true) && f.actions.voice(2350, true), "reservation retained");
    }

    private static void budget() {
        Fixture f = new Fixture();
        Callback cb = new Callback(f.pending, 0);
        check(!f.dispatch(cb, 350, true, 351, true, false), "simulated failure");
        check(f.calls == 1 && !f.pending.current(cb.id, 351), "failure after consume");
        check(!f.actions.ready(349), "budget rollback");
        check(!f.actions.circle(2349, true), "circle blocked at +1999");
        check(!f.actions.voice(2349, true), "voice blocked at +1999");
        check(f.actions.voice(2350, true), "voice allowed at +2000");
        check(!f.actions.voice(5349, true), "voice blocked at +2999");
        check(!f.actions.circle(5349, true), "circle blocked at +2999");
        check(f.actions.circle(5350, true), "circle allowed at +3000");

        f = new Fixture();
        cb = new Callback(f.pending, 0);
        check(f.actions.voice(100, true), "voice during delay");
        check(!f.fire(cb, 350) && f.calls == 0 && f.reservations == 0, "voice takes priority");
        check(!f.pending.current(cb.id, 351), "busy exit burns ticket");
        check(!f.actions.ready(3099) && f.actions.ready(3100), "no extension");
    }

    public static void main(String[] args) {
        timing();
        gates();
        budget();
        System.out.println("D20DispatchTest: " + checks + " checks passed");
    }
}
