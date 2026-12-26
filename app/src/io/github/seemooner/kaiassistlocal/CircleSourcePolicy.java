package io.github.seemooner.kaiassistlocal;

/** Pure policy for Circle-to-Search entry authorization and T-0 foreground verification. */
public final class CircleSourcePolicy {
    public enum Entry { TILE, DOUBLE_POWER, PILL, VTOUCH }
    public enum SourceVerdict { SAFE, BLOCKED, UNKNOWN }
    public enum Decision {
        ALLOW,
        REQUIRE_CONFIRM_ONCE,
        BLOCK_BLACKLIST,
        BLOCK_UNKNOWN_STRICT,
        ABORT_LOCKED,
        ABORT_EXPIRED_OR_MISMATCH
    }

    private CircleSourcePolicy() {}

    static Decision phase1(Entry entry, boolean unlocked, boolean hasBlockedApps,
                           boolean askTilePref, boolean probeAvailable) {
        if (entry == null || !unlocked) return Decision.ABORT_LOCKED;
        switch (entry) {
            case DOUBLE_POWER:
                return Decision.REQUIRE_CONFIRM_ONCE;
            case PILL:
            case VTOUCH:
                return probeAvailable ? Decision.ALLOW : Decision.BLOCK_UNKNOWN_STRICT;
            case TILE:
                if (askTilePref) return Decision.REQUIRE_CONFIRM_ONCE;
                if (hasBlockedApps && !probeAvailable) return Decision.REQUIRE_CONFIRM_ONCE;
                return Decision.ALLOW;
            default:
                return Decision.ABORT_EXPIRED_OR_MISMATCH;
        }
    }

    static Decision phase2(Entry entry, SourceVerdict verdict, boolean unlocked,
                           boolean ticketValid, boolean hasBlockedApps,
                           boolean askTilePref, boolean confirmedOnce) {
        if (entry == null || !unlocked) return Decision.ABORT_LOCKED;
        if (!ticketValid) return Decision.ABORT_EXPIRED_OR_MISMATCH;
        SourceVerdict v = verdict == null ? SourceVerdict.UNKNOWN : verdict;
        if (v == SourceVerdict.BLOCKED) return Decision.BLOCK_BLACKLIST;
        switch (entry) {
            case DOUBLE_POWER:
                return confirmedOnce ? Decision.ALLOW : Decision.ABORT_EXPIRED_OR_MISMATCH;
            case PILL:
            case VTOUCH:
                return v == SourceVerdict.SAFE ? Decision.ALLOW : Decision.BLOCK_UNKNOWN_STRICT;
            case TILE:
                if (askTilePref && !confirmedOnce) return Decision.ABORT_EXPIRED_OR_MISMATCH;
                if (v == SourceVerdict.SAFE) return Decision.ALLOW;
                if (!hasBlockedApps) return Decision.ALLOW;
                return confirmedOnce ? Decision.ALLOW : Decision.BLOCK_UNKNOWN_STRICT;
            default:
                return Decision.ABORT_EXPIRED_OR_MISMATCH;
        }
    }

    static boolean requiresConfirmWhenUnknown(boolean hasBlockedApps, boolean askTilePref) {
        return askTilePref || hasBlockedApps;
    }

    static String confirmMessage(Entry entry, boolean hasBlockedApps, boolean probeAvailable) {
        if (entry == Entry.DOUBLE_POWER) {
            if (hasBlockedApps && !probeAvailable) {
                return "返回上一屏后，系统可能将屏幕截图和上下文交给 Google。当前无障碍未连接，无法自动核对排除名单，请确认上一屏不含受排除应用后再继续。";
            }
            return "返回上一屏后，系统可能将屏幕截图和上下文交给 Google。若没有主动双击电源键，请取消。";
        }
        if (hasBlockedApps && !probeAvailable) {
            return "已配置排除名单，但当前无障碍未连接，无法核验前台应用。请确认返回后的屏幕不含受排除应用或敏感内容，再仅本次继续。";
        }
        return "系统可能将返回后显示的屏幕截图和上下文交给 Google 云端处理。请确认没有敏感内容。";
    }
}
