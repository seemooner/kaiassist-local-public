package io.github.seemooner.kaiassistlocal;
public class BatteryReadingTest {
    public static void main(String[] args) {
        String text = BatteryReading.display(1,4,2,315,4220);
        assert text.startsWith("25%") && text.contains("正在充电");
        assert text.contains("31.5 °C") && text.contains("4220 mV");
        assert BatteryReading.display(0,0,1,Integer.MIN_VALUE,0).startsWith("未知");
        assert BatteryReading.display(101,100,3,0,0).startsWith("未知");
        assert BatteryReading.display(100,100,5,-20,0).contains("-2.0 °C");
        BatteryReading.Snapshot s = BatteryReading.parse(3, 4, 2, 335, 4297);
        assert s.percent == 75 && s.percentText.equals("75%") && s.charging && s.state.equals("正在充电");
        assert s.temperatureText.equals("33.5 °C") && s.voltageText.equals("4297 mV");
        BatteryReading.Snapshot u = BatteryReading.parse(-1, 0, 1, Integer.MIN_VALUE, 0);
        assert u.percent == -1 && u.percentText.equals("未知") && !u.charging;
        System.out.println("Battery readings passed");
    }
}
