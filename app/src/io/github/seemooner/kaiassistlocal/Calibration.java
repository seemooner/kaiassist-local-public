package io.github.seemooner.kaiassistlocal;

import java.util.Collections;

final class Calibration {
    static final String PKG = "com.vivo.vtouch";
    private long start = -1;
    private String candidate;
    private long version;

    void begin(long now) { clear(); start = now; }
    void clear() { start = -1; candidate = null; version = 0; }
    boolean active(long now) {
        if (start < 0 || now < start || now - start >= 30000) clear();
        return start >= 0;
    }
    void observe(long now, long event, String cls, long installed) {
        if (!active(now) || event < start || event > now || candidate != null || installed <= 0) return;
        if (cls != null && cls.length() <= 255 &&
                VtouchPolicy.allow(PKG,cls,Collections.singleton(cls),true,true,false)) {
            candidate = cls;
            version = installed;
        }
    }
    String peek(long now,long installed) {
        return active(now) && installed == version ? candidate : null;
    }
}
