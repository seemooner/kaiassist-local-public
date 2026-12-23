package io.github.seemooner.kaiassistlocal;
public final class BackdropTest {
    public static void main(String[] args) {
        String pkg="com.vivo.ai.copilot", id=pkg+":id/assistant_root", cls="android.widget.FrameLayout";
        assert DismissPolicy.backdrop(id,cls,pkg,7,7,450,true,true,true);
        for (String other : new String[]{null,"",pkg+":id/send_msg",pkg+":id/input_box",id+"2"})
            assert !DismissPolicy.backdrop(other,cls,pkg,7,7,100,true,true,true);
        assert !DismissPolicy.backdrop(id,"android.widget.EditText",pkg,7,7,100,true,true,true);
        assert !DismissPolicy.backdrop(id,cls,"other",7,7,100,true,true,true);
        assert !DismissPolicy.backdrop(id,cls,pkg,7,8,100,true,true,true);
        assert !DismissPolicy.backdrop(id,cls,pkg,7,7,451,true,true,true);
        assert !DismissPolicy.backdrop(id,cls,pkg,7,7,-1,true,true,true);
        assert !DismissPolicy.backdrop(id,cls,pkg,7,7,100,false,true,true);
        assert !DismissPolicy.backdrop(id,cls,pkg,7,7,100,true,false,true);
        assert !DismissPolicy.backdrop(id,cls,pkg,7,7,100,true,true,false);
        assert DismissPolicy.singleBack(7,7,pkg,1,true,720);
        assert DismissPolicy.singleBack(7,7,pkg,1,true,1100);
        assert !DismissPolicy.singleBack(7,7,pkg,1,true,1101);
        assert !DismissPolicy.singleBack(7,7,pkg,1,true,719);
        assert !DismissPolicy.singleBack(7,7,pkg,2,true,800);
        assert !DismissPolicy.singleBack(7,7,pkg,1,false,800);
        assert !DismissPolicy.singleBack(7,8,pkg,1,true,800);
        assert !DismissPolicy.singleBack(7,7,"com.google.android.apps.bard",1,true,800);
        System.out.println("Backdrop eligibility checks passed");
    }
}
