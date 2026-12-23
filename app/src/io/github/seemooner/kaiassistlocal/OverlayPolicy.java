package io.github.seemooner.kaiassistlocal;

final class OverlayPolicy {
    static boolean supported(int api,String model,boolean circle) {
        return api == 36 && "V2307A".equals(model) && !circle;
    }

    static boolean voiceOnly(int flags,int gesture,int context,int screenshot) {
        return flags == gesture && gesture != 0 && (flags & (context | screenshot)) == 0;
    }
}
