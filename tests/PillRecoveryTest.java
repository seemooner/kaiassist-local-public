package io.github.seemooner.kaiassistlocal;

public final class PillRecoveryTest {
    private static int checks;

    private static void check(boolean cond, String label) {
        checks++;
        if (!cond) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        PillRecovery r = new PillRecovery();
        check(!r.active(0), "initially inactive at 0");
        check(!r.active(1000), "initially inactive at 1000");
        check(!r.consumeWindowEvent(1000, true), "initially no event token");

        r.start(-1);
        check(!r.active(0), "negative start ignored");
        check(!r.consumeWindowEvent(0, true), "negative start leaves no token");

        r.start(0);
        check(r.active(0), "zero start accepted");
        check(r.active(1999), "zero start active before expiry");
        check(!r.active(2000), "zero start expires at window");

        r.start(1000);
        r.start(-1);
        check(!r.active(1000), "invalid restart clears active window");
        check(!r.consumeWindowEvent(1000, true), "invalid restart clears event token");

        r.start(Long.MAX_VALUE - 500L);
        check(r.active(Long.MAX_VALUE), "high timestamp stays active without overflow");

        r.start(1000);
        check(r.active(1000), "active at start");
        check(r.active(1250), "active at first retry");
        check(r.active(2000), "active at second retry");
        check(r.active(2999), "active just before expiry");
        check(!r.active(3000), "expired at window boundary");
        check(!r.active(2500), "stays cleared after expiry even if clock reads earlier");

        r.start(5000);
        check(!r.active(4999), "clock rollback clears recovery");
        check(!r.active(5000), "stays cleared after rollback");

        r.start(10000);
        check(!r.consumeWindowEvent(10100, false), "invisible window event rejected");
        check(r.active(10100), "invisible rejection keeps window active");
        check(r.consumeWindowEvent(10200, true), "visible window event consumes token once");
        check(!r.consumeWindowEvent(10300, true), "second window event rejected");
        check(r.active(10300), "consuming event token keeps timer window active");

        r.clear();
        check(!r.active(10400), "clear deactivates window");
        check(!r.consumeWindowEvent(10400, true), "clear removes event token");

        r.start(20000);
        check(r.active(20000), "restart activates new window");
        check(r.consumeWindowEvent(20050, true), "restart refreshes event token");
        check(!r.consumeWindowEvent(20100, true), "refreshed token consumed once");

        r.start(30000);
        check(!r.consumeWindowEvent(29999, true), "rollback during consumeWindowEvent rejected");
        check(!r.active(30000), "rollback during consumeWindowEvent clears state");

        r.start(40000);
        check(!r.consumeWindowEvent(42000, true), "expired consumeWindowEvent rejected");
        check(!r.active(41000), "expired consumeWindowEvent clears state");

        System.out.println("PillRecovery tests passed: " + checks + " checks");
    }
}
