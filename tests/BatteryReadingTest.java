package io.github.seemooner.kaiassistlocal;
public class BatteryReadingTest {
    public static void main(String[] args) {
        String text = BatteryReading.display(1,4,2,315,4220);
        assert text.startsWith("25%") && text.contains("正在充电");
        assert text.contains("31.5 °C") && text.contains("4220 mV");
        assert BatteryReading.display(0,0,1,Integer.MIN_VALUE,0).startsWith("未知");
        assert BatteryReading.display(101,100,3,0,0).startsWith("未知");
        assert BatteryReading.display(100,100,5,-20,0).contains("-2.0 °C");
        System.out.println("Battery readings passed");
    }
}
