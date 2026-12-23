package io.github.seemooner.kaiassistlocal;

import java.util.Collections;

public final class MicWindowTest {
    public static void main(String[] args) {
        String g = "com.google.android.googlequicksearchbox";
        String f = "com.google.android.apps.search.assistant.surfaces.voice.robin.ui.floaty.activity.FloatyActivity";
        assert MicWindow.matches(-1,7,true,g,f);
        assert MicWindow.matches(7,7,false,g,"android.widget.FrameLayout");
        assert !MicWindow.matches(7,8,false,g,f);
        assert !MicWindow.matches(-1,7,false,g,f);
        assert !MicWindow.matches(-1,-1,true,g,f);
        assert !MicWindow.matches(-1,7,true,g,"other.FloatyActivity");
        assert !MicWindow.matches(-1,7,true,"com.google.android.apps.bard",f);
        assert !MicWindow.matches(-1,7,true,null,null);
        assert !MicWindow.fresh(100,100,99);
        assert !MicWindow.fresh(100,101,102);
        assert MicWindow.fresh(100,600,100);
        assert !MicWindow.fresh(100,601,100);
        assert MicWindow.fresh(100,3099,3098);
        assert !MicWindow.fresh(100,3100,3100);
        assert MicWindow.stopControl("停止聆听");
        assert MicWindow.stopControl("STOP RECORDING");
        assert !MicWindow.stopControl("Microphone");
        WindowGuard source = new WindowGuard(Collections.emptySet());
        source.add(41,"com.example.source");
        source.add(42,g);
        assert source.singleSource() && !source.safeForPill();
        source.add(43,"com.example.other");
        assert !source.singleSource();
        // A delayed tile that overlaps a voice request must not share the new overlay.
        LaunchTicket pending = new LaunchTicket();
        AssistantActions actions = new AssistantActions();
        long id = pending.begin(100);
        assert actions.voice(150,true);
        assert !pending.consume(id,450,actions.ready(450));
        assert !pending.consume(id,3150,true);
        assert actions.circle(3150,true);
        assert !actions.ready(3151);
        assert !actions.voice(5149,true);
        assert actions.voice(5150,true);
        long stale = pending.begin(6000);
        assert pending.current(stale,6350);
        long latest = pending.begin(6351);
        assert !pending.consume(stale,6352,true);
        assert pending.current(latest,6951);
        assert !pending.consume(latest,6952,true);
        long revoked = pending.begin(7000);
        assert pending.current(revoked,7350);
        assert !pending.consume(revoked,7351,false);
        assert !pending.current(revoked,7352);
        System.out.println("Microphone window, event age and split-screen checks passed");
    }
}
