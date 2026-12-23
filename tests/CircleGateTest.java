package io.github.seemooner.kaiassistlocal;

import java.util.function.BooleanSupplier;

public final class CircleGateTest {
    private static int checks;

    private static void check(boolean value) {
        checks++;
        if (!value) throw new AssertionError("Circle gate check " + checks);
    }

    public static void main(String[] args) {
        check(CircleGate.fixedRoute(36,"V2307A"));
        check(!CircleGate.fixedRoute(35,"V2307A"));
        check(!CircleGate.fixedRoute(37,"V2307A"));
        check(!CircleGate.fixedRoute(36,"V2307A "));
        check(!CircleGate.fixedRoute(36,null));
        check(!OverlayPolicy.supported(36,"V2307A",true));
        BooleanSupplier yes = () -> true;
        for (int bits=0;bits<8;bits++) {
            int mask = bits;
            for (long elapsed : new long[]{-1,0,350,599,600,601}) {
                CircleGate g = new CircleGate(100);
                boolean ok = g.take(() -> 100+elapsed,() -> (mask&1)!=0,() -> (mask&2)!=0,() -> (mask&4)!=0);
                check(ok == (mask==7 && elapsed>=0 && elapsed<=600));
                check(!g.take(() -> 100,yes,yes,yes));
            }
        }
        for (long end : new long[]{100,101,700,701}) {
            long[] clock = {101};
            check(new CircleGate(100).take(() -> clock[0],yes,() -> {
                clock[0]=end;
                return true;
            },yes) == (end==101 || end==700));
        }
        LaunchTicket pending = new LaunchTicket();
        long first = pending.begin(0);
        long second = pending.begin(1);
        check(!pending.consume(first,2,false));
        check(pending.current(second,2));
        check(!pending.consume(second,3,false));
        check(!pending.current(second,4));
        CircleGate nested = new CircleGate(0);
        check(nested.take(() -> 0,yes,() -> {
            check(!nested.take(() -> 0,yes,yes,yes));
            return true;
        },yes));
        check(!new CircleGate(-1).take(() -> 0,yes,yes,yes));
        check(!new CircleGate(0).take(() -> 1,() -> false,() -> {
            throw new AssertionError("source queried without consent");
        },yes));
        System.out.println("CircleGateTest: "+checks+" checks passed");
    }
}
