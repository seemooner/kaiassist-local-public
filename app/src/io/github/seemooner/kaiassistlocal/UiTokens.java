package io.github.seemooner.kaiassistlocal;

/** Semantic color and spacing tokens derived from Palette for light and dark modes. */
final class UiTokens {
    static final int PAD = 16;
    static final int GAP = 12;
    static final int CARD_RADIUS = 16;
    static final int BTN_RADIUS = 12;
    static final int MIN_TOUCH_DP = 48;
    static final int MIN_ROW_DP = 52;
    static final int MAX_CONTENT_DP = 640;

    static boolean constrainWidth(int screenWidthDp) {
        return screenWidthDp > MAX_CONTENT_DP;
    }

    final Palette base;
    final int surface, surfaceSoft, divider;
    final int okBg, okInk, okBorder;
    final int warnBg, warnInk, warnBorder;
    final int errBg, errInk, errBorder;
    final int barDim, barLive, ripple;

    UiTokens(Palette base) {
        this.base = base;
        if (base.dark) {
            surface = 0xff16221f;
            surfaceSoft = 0xff1d2c28;
            divider = 0xff263833;
            okBg = 0xff16302a;
            okInk = 0xff84e4c8;
            okBorder = 0xff2a5b4f;
            warnBg = 0xff2e2414;
            warnInk = 0xfff4d397;
            warnBorder = 0xff5a4420;
            errBg = 0xff321b1b;
            errInk = 0xfff7b8b8;
            errBorder = 0xff633030;
            barDim = 0xff334a44;
            barLive = base.accent;
            ripple = 0x2084e4c8;
        } else {
            surface = 0xffffffff;
            surfaceSoft = 0xffebf1ee;
            divider = 0xffd6e0dc;
            okBg = 0xffe5f3ee;
            okInk = 0xff07594f;
            okBorder = 0xffb8dad0;
            warnBg = 0xfffdf4e4;
            warnInk = 0xff6a4408;
            warnBorder = 0xffe7cfa0;
            errBg = 0xfffceeee;
            errInk = 0xff7d1f1f;
            errBorder = 0xffe7bdbd;
            barDim = 0xffbfd0ca;
            barLive = base.accent;
            ripple = 0x1a07594f;
        }
    }
}
