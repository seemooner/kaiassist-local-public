package io.github.seemooner.kaiassistlocal;

import static io.github.seemooner.kaiassistlocal.OverlayObservation.State.*;

public final class OverlayObservationTest {
    private static final String GOOGLE = "com.google.android.googlequicksearchbox";
    private static final String FLOATY = "com.google.android.apps.search.assistant.surfaces.voice.robin.ui.floaty.activity.FloatyActivity";

    public static void main(String[] args) {
        OverlayObservation s = new OverlayObservation();
        assert s.read(10000) == NONE;
        s.record(false,10000,1000);
        s.observe(10001,1001,1001,1,GOOGLE,FLOATY);
        assert s.read(10001) == REJECTED;
        s.record(true,11000,2000);
        s.observe(11001,2001,1999,1,GOOGLE,FLOATY);
        s.observe(11001,2001,2002,1,GOOGLE,FLOATY);
        s.observe(11001,2001,2001,-1,GOOGLE,FLOATY);
        s.observe(11001,2001,2001,1,"other",FLOATY);
        s.observe(11001,2001,2001,1,GOOGLE,"other.FloatyActivity");
        s.observe(11502,2502,2001,1,GOOGLE,FLOATY);
        assert s.read(15999) == PENDING;
        s.observe(16000,2600,2600,1,GOOGLE,FLOATY);
        assert s.read(16000) == UNCONFIRMED;
        s.record(true,17000,3000);
        s.observe(17100,3100,3099,1,GOOGLE,FLOATY);
        assert s.read(17100) == OBSERVED;
        assert s.read(136999) == OBSERVED;
        assert s.read(137000) == NONE;
        s.record(true,140000,4000);
        s.record(true,140500,4500);
        s.observe(140510,4510,4499,1,GOOGLE,FLOATY);
        assert s.read(140510) == PENDING;
        s.clear();
        assert s.read(140511) == NONE;
        s.record(true,150000,5000);
        assert s.read(149999) == NONE;
        System.out.println("Overlay observation lifecycle passed");
    }
}
