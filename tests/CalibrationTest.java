package io.github.seemooner.kaiassistlocal;
public final class CalibrationTest {
    public static void main(String[] args) {
        Calibration c = new Calibration();
        String cls = "com.vivo.vtouch.SyntheticOverlay";
        c.begin(100);
        c.observe(101,99,cls,1);
        c.observe(102,102,cls+"Camera",1);
        assert c.peek(103,1) == null;
        c.observe(104,104,cls,1);
        c.observe(105,105,cls+"Two",1);
        assert cls.equals(c.peek(106,1));
        assert c.peek(106,2) == null;
        assert c.peek(30100,1) == null;
        c.begin(100);
        assert !c.active(99);
        c.begin(110);
        c.clear();
        assert !c.active(111);
        System.out.println("Calibration tests passed");
    }
}
