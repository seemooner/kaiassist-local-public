package io.github.seemooner.kaiassistlocal;

import android.content.Context;

import android.os.*;

public final class BridgeProvider extends rikka.shizuku.ShizukuProvider {
    public BridgeProvider() { disableAutomaticSuiInitialization(); }

    static boolean trusted(Context c) {
        return AppTrust.trusted(c,MANAGER_APPLICATION_ID);
    }

    @Override public Bundle call(String method,String arg,Bundle extras) {
        int uid = Binder.getCallingUid();
        if ((uid != 0 && uid != 2000) || !METHOD_SEND_BINDER.equals(method)) return null;
        long identity = Binder.clearCallingIdentity();
        boolean ok;
        try { ok = trusted(getContext()); }
        finally { Binder.restoreCallingIdentity(identity); }
        return ok ? super.call(method,arg,extras) : null;
    }
}
