package io.github.seemooner.kaiassistlocal;

public final class BridgeSessionTest {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("session check " + checks);
        checks++;
    }

    public static void main(String[] args) {
        BridgeSession session = new BridgeSession();
        check(!session.current(null));
        check(!session.accepts(0));
        check(session.retry(null) == -1);
        Object first = session.begin();
        check(session.current(first));
        check(!session.accepts(5000));
        check(session.retry(first) == 250);
        check(session.retry(first) == 1000);
        check(session.retry(first) == -1);
        check(!session.accepts(Long.MAX_VALUE));
        Object next = session.begin();
        check(!session.current(first));
        check(!session.ready(first,200));
        check(session.retry(first) == -1);
        check(session.retry(next) == 250);
        check(!session.ready(next,-1));
        check(session.ready(next,201));
        check(!session.ready(next,202));
        check(session.retry(next) == -1);
        check(!session.accepts(200));
        check(session.accepts(201));
        check(session.accepts(202));
        session.end();
        session.end();
        check(!session.accepts(203));
        check(!session.ready(next,204));
        check(session.retry(next) == -1);
        Object back = session.begin();
        check(!session.accepts(205));
        check(session.ready(back,206));
        check(!session.accepts(205));
        check(session.accepts(206));
        for (int value : new int[]{Integer.MIN_VALUE,-1,0,1,2,3,Integer.MAX_VALUE}) {
            boolean side = value==1 || value==2;
            check(PillPlacement.side(value)==(side ? value : 0));
            check(PillPlacement.inset(value)==(side ? 24 : 0));
        }
        System.out.println("BridgeSessionTest: "+checks+" checks passed");
    }
}
