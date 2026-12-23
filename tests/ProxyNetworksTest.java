package io.github.seemooner.kaiassistlocal;

public final class ProxyNetworksTest {
    public static void main(String[] args) {
        int count = 0;
        for (int flags = 0; flags < 128; flags++) {
            ProxyNetworks state = new ProxyNetworks();
            state.observe((flags&1)!=0,(flags&2)!=0,(flags&4)!=0,(flags&8)!=0,(flags&16)!=0);
            state.observe(false,(flags&32)!=0,true,true,true);
            boolean sent = state.claim(new ProxyStartPolicy(),0,350,true,true,true,(flags&64)!=0);
            assert sent == (flags == (1|4|8|16|64)) : flags;
            count++;
        }
        ProxyNetworks one = new ProxyNetworks();
        one.observe(true,false,true,true,true);
        ProxyStartPolicy budget = new ProxyStartPolicy();
        assert !one.claim(budget,0,351,true,true,true,true);
        assert !one.claim(budget,8,7,true,true,true,true);
        assert one.claim(budget,0,350,true,true,true,true);
        one.observe(true,false,true,true,true);
        assert !one.claim(new ProxyStartPolicy(),0,350,true,true,true,true);
        assert ProxyNetworks.delay(10,360) == 150;
        assert ProxyNetworks.delay(10,450) == 60;
        assert ProxyNetworks.delay(10,610) == 0;
        // Replay the phone sequence through the network and ticket checks.
        ProxyStartPolicy session = new ProxyStartPolicy();
        ProxyNetworks clear = new ProxyNetworks();
        clear.observe(true,false,true,true,true);
        ProxyNetworks tunnel = new ProxyNetworks();
        tunnel.observe(true,false,true,true,true);
        tunnel.observe(false,true,false,true,true);
        assert clear.claim(session,0,100,true,true,true,true);
        session.observed(100,2100);
        assert !tunnel.claim(session,9000,9100,true,true,true,true);
        assert !clear.claim(session,12400,13000,true,true,true,true);
        assert !clear.claim(session,13000,13100,true,true,true,false);
        assert clear.claim(session,13000,13100,true,true,true,true);
        assert !clear.claim(session,20000,20100,true,true,true,true);
        System.out.println("Proxy network snapshots passed: "+count+" combinations and 7 boundary cases");
    }
}
