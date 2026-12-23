package io.github.seemooner.kaiassistlocal;

import java.util.Set;

final class BadgeRules {
    static boolean eligible(Set<String> chosen,String pkg,boolean ownProfile,
                            boolean ongoing,boolean summary,boolean secret) {
        return ownProfile && !ongoing && !summary && !secret && BlockedApps.valid(pkg)
                && chosen != null && chosen.contains(pkg);
    }
}
