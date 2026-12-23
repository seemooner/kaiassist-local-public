package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.content.pm.*;
import android.os.Process;
import java.util.*;

final class VivoBadge {
    private static final String HOME = "com.bbk.launcher2";

    static boolean publish(Context c,String pkg,int count) {
        try {
            PackageManager pm = c.getPackageManager();
            ApplicationInfo home = pm.getApplicationInfo(HOME,0);
            if ((home.flags & ApplicationInfo.FLAG_SYSTEM)==0) return false;
            List<LauncherActivityInfo> list = c.getSystemService(LauncherApps.class)
                    .getActivityList(pkg,Process.myUserHandle());
            if (list == null || list.isEmpty()) return false;
            ComponentName target = list.get(0).getComponentName();
            if (!pkg.equals(target.getPackageName())) return false;
            for (String action : new String[]{"launcher.action.CHANGE_APPLICATION_NOTIFICATION_NUM",
                    "abe.action.CHANGE_APPLICATION_NOTIFICATION_NUM"}) {
                c.sendBroadcast(new Intent(action).setPackage(HOME)
                        .putExtra("packageName",pkg).putExtra("className",target.getClassName())
                        .putExtra("notificationNum",Math.min(999,Math.max(0,count))));
            }
            return true;
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return false;
        }
    }
}
