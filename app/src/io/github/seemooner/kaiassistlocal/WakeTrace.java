package io.github.seemooner.kaiassistlocal;

import java.util.LinkedHashSet;

final class WakeTrace {
    private long start = -1;
    private final LinkedHashSet<String> rows = new LinkedHashSet<>();
    private int events;

    void begin(long now) { clear(); start = now; }
    void clear() { start = -1; events = 0; rows.clear(); }
    boolean active(long now) {
        if (start < 0 || now < start || now-start >= 120000) {
            clear();
            return false;
        }
        return true;
    }

    void event(long now,String pkg,String cls,boolean state,long age,boolean window) {
        if (!active(now) || !TriggerGate.accepts(pkg)) return;
        events++;
        if (cls == null || cls.length()>160 || !cls.matches("[a-zA-Z_$][a-zA-Z0-9_$.]*")) cls = "unknown";
        if (rows.size()<48) rows.add((state ? "STATE " : "CONTENT ")+pkg+" "+cls
                +(window ? "" : " NO_WINDOW")+(age<0 ? " FUTURE" : age>150 ? " LATE" : " FRESH"));
    }

    void step(long now,String fixed) {
        if (active(now) && rows.size()<80) rows.add("STEP "+fixed);
    }

    String report(long now) {
        return active(now) ? "ACTIVE events="+events+"\n"+String.join("\n",rows) : "OFF";
    }
}
