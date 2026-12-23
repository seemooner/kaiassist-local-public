package io.github.seemooner.kaiassistlocal;

final class BatteryReading {
    static String display(int level,int scale,int status,int temperature,int voltage) {
        String percent = scale > 0 && level >= 0 && level <= scale
                ? Math.round(level*100.0/scale)+"%" : "未知";
        String state;
        switch(status) {
            case 2: state="正在充电"; break;
            case 3: state="正在放电"; break;
            case 4: state="未充电"; break;
            case 5: state="电量已满"; break;
            default: state="状态未知";
        }
        return percent+"  ·  "+state+"\n\n电池温度  "
                +(temperature == Integer.MIN_VALUE ? "未知" : temperature/10.0+" °C")
                +"\n电池电压  "+(voltage > 0 ? voltage+" mV" : "未知");
    }
}
