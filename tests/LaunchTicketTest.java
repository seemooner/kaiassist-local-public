package io.github.seemooner.kaiassistlocal;
public class LaunchTicketTest {
    public static void main(String[] args) {
        LaunchTicket t = new LaunchTicket();
        assert !t.consume(0,0,true);
        long stale = t.begin(1), current = t.begin(2);
        assert !t.consume(stale,3,true);
        assert t.consume(current,602,true);
        assert !t.consume(current,602,true);
        assert !t.consume(t.begin(0),601,true);
        assert !t.consume(t.begin(-1),0,true);
        assert !t.consume(t.begin(3),2,true);
        long denied = t.begin(1);
        assert !t.consume(denied,2,false);
        assert !t.consume(denied,3,true);
        long stopped = t.begin(10);
        t.cancel();
        assert !t.consume(stopped,11,true);
        System.out.println("LaunchTicket checks passed");
    }
}
