package io.github.seemooner.kaiassistlocal;

public final class D21ReconnectTest {
    private static int checks;

    private static void check(boolean expected, String name) {
        if (!expected) throw new AssertionError(name);
        checks++;
    }

    private static final class Session {
        final Object token = new Object();
        final LaunchTicket tickets = new LaunchTicket();
    }

    // Synthetic launchOnce gates only; no Android callbacks, preferences, or dispatch.
    private static final class Fixture {
        final ServiceOwner owner = new ServiceOwner();
        boolean on = true;
        int calls;
        boolean fire(Session session, long id, long now) {
            if (!session.tickets.consume(id, now, owner.owns(session.token))) return false;
            if (!on || !owner.owns(session.token)) return false;
            calls++;
            return true;
        }
    }

    private static void takeover() {
        Fixture f = new Fixture();
        Session old = new Session(), next = new Session();
        f.owner.bind(old.token);
        long stale = old.tickets.begin(100);
        f.owner.bind(next.token);
        long fresh = next.tickets.begin(110);
        check(stale == fresh, "independent services can reuse numeric IDs");
        check(!f.owner.owns(old.token), "old ownership ends at bind");
        check(!f.owner.release(old.token), "late release rejected");
        check(!f.owner.release(old.token), "repeated stale release rejected");
        check(f.owner.owns(next.token), "new owner survives old cleanup");
        check(old.tickets.current(stale, 120), "old ticket still valid by age alone");
        check(!f.fire(old, stale, 120), "owner gate rejects timely old callback");
        check(!old.tickets.current(stale, 120), "rejected old callback consumes old ticket");
        check(!f.fire(old, stale, 121), "old callback replay rejected");
        check(next.tickets.current(fresh, 121), "old callback does not consume new ticket");
        check(f.calls == 0, "no effects from old callback");
        check(f.fire(next, fresh, 122), "new callback dispatches");
        check(!f.fire(next, fresh, 123), "new callback one-shot");
        check(f.calls == 1, "one new dispatch");
    }

    private static void reconnect() {
        Fixture f = new Fixture();
        Session a = new Session();
        f.owner.bind(a.token);
        long before = a.tickets.begin(200);
        check(f.owner.release(a.token), "current owner detaches");
        a.tickets.cancel(); // model explicit detach cancellation
        check(!f.owner.release(a.token), "second detach does not release");
        check(!f.fire(a, before, 201), "disconnected callback inert");
        f.owner.bind(a.token);
        long after = a.tickets.begin(210);
        check(after != before, "same instance gets a different ticket");
        check(!f.fire(a, before, 220), "old callback inert even with ownership restored");
        check(a.tickets.current(after, 220), "old ID does not consume new");
        check(f.fire(a, after, 220), "new request works after reconnect");

        long pending = a.tickets.begin(221);
        f.on = false;
        check(!f.fire(a, pending, 225), "explicit off denies even with current ownership");
        check(!a.tickets.current(pending, 225), "off callback does not stay pending");
        f.on = true;
        check(!f.fire(a, pending, 226), "turning on cannot replay off request");
        check(f.calls == 1, "only the fresh reconnect request dispatched");
    }

    private static void recovery() {
        for (boolean resume : new boolean[]{false,true}) {
            check(RecoveryPolicy.boot(7,7,resume) == RecoveryPolicy.Boot.NONE,
                  "same boot does not toggle or record");
            check(RecoveryPolicy.boot(7,8,resume) == (resume ? RecoveryPolicy.Boot.RECORD
                  : RecoveryPolicy.Boot.PAUSE), "changed boot respects explicit resume");
            check(RecoveryPolicy.boot(8,7,resume) == (resume ? RecoveryPolicy.Boot.RECORD
                  : RecoveryPolicy.Boot.PAUSE), "rollback also counts as a change");
            check(RecoveryPolicy.boot(-1,7,resume) == RecoveryPolicy.Boot.RECORD,
                  "first available count records baseline");
            check(RecoveryPolicy.boot(7,-1,resume) == RecoveryPolicy.Boot.NONE,
                  "missing current count cannot establish change");
            for (boolean on : new boolean[]{false,true}) {
                boolean expected = on && !resume;
                check(RecoveryPolicy.unverified(true,7,-1,resume,on) == expected,
                      "cold start missing current count");
                check(RecoveryPolicy.unverified(true,-1,7,resume,on) == expected,
                      "cold start missing previous count");
                check(RecoveryPolicy.unverified(true,-1,-1,resume,on) == expected,
                      "cold start both counts missing");
                check(!RecoveryPolicy.unverified(false,7,-1,resume,on),
                      "not process-first: unavailable count alone does not pause");
                check(!RecoveryPolicy.unverified(true,7,7,resume,on),
                      "verified cold start need not be paused");
            }
        }
        check(RecoveryPolicy.link(true,false,true) == RecoveryPolicy.Link.WAITING, "enabled != bound");
        check(RecoveryPolicy.link(false,true,true) == RecoveryPolicy.Link.OFF, "off takes priority");
        check(RecoveryPolicy.link(true,true,true) == RecoveryPolicy.Link.CONNECTED, "connected policy result");
        check(RecoveryPolicy.link(true,false,false) == RecoveryPolicy.Link.DISABLED, "no permission");
        check(RecoveryPolicy.link(true,false,null) == RecoveryPolicy.Link.UNKNOWN, "cannot verify permission");
        Fixture f = new Fixture();
        Session s = new Session();
        check(!f.fire(s, s.tickets.begin(10), 20), "waiting has no owner to dispatch");
        check(f.calls == 0, "permission state alone does not run a request");
    }

    public static void main(String[] args) {
        takeover();
        reconnect();
        recovery();
        System.out.println("D21ReconnectTest: " + checks + " checks passed");
    }
}
