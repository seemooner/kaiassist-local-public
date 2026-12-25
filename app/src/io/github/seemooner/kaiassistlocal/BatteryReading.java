package io.github.seemooner.kaiassistlocal;

final class BatteryReading {
    static final class Snapshot {
        final int percent; // -1 when unknown
        final String percentText;
        final String state;
        final boolean charging;
        final String temperatureText;
        final String voltageText;

        Snapshot(int percent, String percentText, String state, boolean charging,
                 String temperatureText, String voltageText) {
            this.percent = percent;
            this.percentText = percentText;
            this.state = state;
            this.charging = charging;
            this.temperatureText = temperatureText;
            this.voltageText = voltageText;
        }
    }

    static Snapshot parse(int level, int scale, int status, int temperature, int voltage) {
        int pct = (scale > 0 && level >= 0 && level <= scale) ? (int) Math.round(level * 100.0 / scale) : -1;
        String percentText = pct >= 0 ? pct + "%" : "未知";
        String state;
        boolean charging = false;
        switch (status) {
            case 2: state = "正在充电"; charging = true; break;
            case 3: state = "正在放电"; break;
            case 4: state = "未充电"; break;
            case 5: state = "电量已满"; charging = true; break;
            default: state = "状态未知";
        }
        String tempText = temperature == Integer.MIN_VALUE ? "未知" : (temperature / 10.0) + " °C";
        String voltText = voltage > 0 ? voltage + " mV" : "未知";
        return new Snapshot(pct, percentText, state, charging, tempText, voltText);
    }

    static String display(int level, int scale, int status, int temperature, int voltage) {
        Snapshot s = parse(level, scale, status, temperature, voltage);
        return s.percentText + "  ·  " + s.state + "\n\n电池温度  "
                + s.temperatureText + "\n电池电压  " + s.voltageText;
    }
}
