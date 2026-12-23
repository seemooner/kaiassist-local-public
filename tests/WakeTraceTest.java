package io.github.seemooner.kaiassistlocal;

public class WakeTraceTest {
    public static void main(String[] args) {
        WakeTrace t = new WakeTrace();
        String pkg="com.vivo.ai.copilot";
        assert !t.active(0);
        t.begin(1);
        t.event(2,"com.other","Forbidden",true,1,true);
        t.event(3,pkg,"Invalid\nText",false,155,false);
        t.event(4,pkg,"android.app.Dialog",true,150,true);
        t.step(5,"MATCH");
        String report=t.report(6);
        assert report.contains("events=2") && report.contains("NO_WINDOW LATE");
        assert !report.contains("Forbidden") && !report.contains("Invalid");
        assert report.contains("android.app.Dialog FRESH") && report.contains("STEP MATCH");
        assert t.report(120001).equals("OFF");
        t.begin(120002);
        assert !t.report(120003).contains("Dialog");
        t.clear();
        assert !t.active(120004);
        System.out.println("Wake trace filtering and expiry passed");
    }
}
