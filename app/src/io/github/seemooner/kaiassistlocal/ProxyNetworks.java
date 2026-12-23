package io.github.seemooner.kaiassistlocal;

/** One short-lived snapshot. Never retain network IDs or addresses. */
final class ProxyNetworks {
    private int defaults;
    private boolean vpn, online;

    void observe(boolean active,boolean tunnel,boolean notVpn,boolean internet,boolean validated) {
        vpn |= tunnel || !notVpn;
        if (active) {
            defaults++;
            online = internet && validated;
        }
    }

    boolean claim(ProxyStartPolicy budget,long issued,long now,boolean enabled,boolean trusted,
                  boolean unlocked,boolean unchanged) {
        if (issued < 0 || now < issued || now-issued > MAX_DISPATCH_MS) return false;
        return budget.claim(now,enabled,trusted,unlocked,online,vpn,defaults == 1 && unchanged);
    }

    private static final long TARGET_SETTLE_MS = 250;
    private static final long MARGIN_MS = 100;

    static final long MAX_DISPATCH_MS = LaunchTicket.MAX_AGE_MS - MARGIN_MS - 150L;

    static boolean observationDue(long issued,long now) {
        return issued >= 0 && now >= issued && now-issued >= 2000L && now-issued <= 7500L;
    }

    static long delay(long issued,long now) {
        if (issued < 0 || now < issued) return 0;
        return Math.max(0,Math.min(TARGET_SETTLE_MS,LaunchTicket.MAX_AGE_MS-MARGIN_MS-(now-issued)));
    }
}
