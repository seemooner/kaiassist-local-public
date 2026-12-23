package io.github.seemooner.kaiassistlocal;

import java.util.Set;

public class MicSourceTest {
    private static WindowGuard app(int id) {
        WindowGuard g = new WindowGuard(Set.of("com.example.blocked"));
        g.add(id,"com.example.safe");
        return g;
    }

    public static void main(String[] args) {
        MicSource m = new MicSource();
        WindowGuard one = app(1), two = app(2), split = app(1), ime = app(1), denied = app(1);
        split.add(2,"com.example.other");
        ime.inputMethod();
        denied.add(3,"com.example.blocked");
        assert !ime.safeForPill();
        for (WindowGuard g : new WindowGuard[]{null,split,ime,denied,new WindowGuard(Set.of())}) {
            assert m.permits(g,true,false,false,true) && !m.ready();
            assert m.permits(one,false,false,false,true) && !m.ready();
            assert !m.permits(g,true,true,true,false) && !m.ready();
            assert !m.permits(one,false,true,true,false);
            assert m.permits(one,true,false,false,true) && m.ready();
            assert m.permits(g,false,false,false,true) && !m.ready();
            assert m.permits(one,false,false,false,true) && !m.ready();
        }
        for (WindowGuard g : new WindowGuard[]{split,ime}) {
            assert m.permits(g,true,true,false,true) && !m.ready();
            assert m.permits(g,false,true,false,true) && !m.ready();
        }
        assert !m.permits(denied,true,true,false,true);
        assert !m.permits(null,true,true,false,true);
        assert m.permits(one,true,true,false,true) && m.ready();
        assert m.permits(app(1),false,true,false,true) && m.ready();
        assert !m.permits(two,false,true,false,true) && !m.ready();
        assert m.permits(one,true,false,false,true);
        assert m.permits(two,false,false,false,true) && !m.ready();
        assert m.permits(one,true,true,true,false) && !m.ready();
        assert m.permits(app(1),false,true,true,false);
        assert !m.permits(two,false,true,true,false);
        assert m.permits(one,true,false,false,false) && !m.ready();
        m.clear();
        assert m.permits(one,false,false,false,true) && !m.ready();
    }
}
