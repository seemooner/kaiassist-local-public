package io.github.seemooner.kaiassistlocal;

public final class ThemeContrastTest {
    private static final int BLACK = 0xff000000;
    private static final int WHITE = 0xffffffff;
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static void near(double actual, double expected, String message) {
        check(Math.abs(actual - expected) <= 1e-12, message + ": " + actual);
    }

    private static void rejects(Runnable call, String message) {
        try {
            call.run();
        } catch (IllegalArgumentException expected) {
            checks++;
            return;
        }
        throw new AssertionError(message);
    }

    public static void main(String[] args) {
        near(ThemeContrast.ratio(0xff3972a1, 0xff3972a1), 1, "same color");
        near(ThemeContrast.ratio(BLACK, WHITE), 21, "black and white");
        near(ThemeContrast.ratio(WHITE, BLACK), 21, "white and black");
        check(ThemeContrast.ratio(0xff12ab9d, 0xffeecc44)
                == ThemeContrast.ratio(0xffeecc44, 0xff12ab9d), "mixed-color symmetry");
        near(ThemeContrast.ratio(0xffff0000, BLACK), 5.252, "red luminance");
        near(ThemeContrast.ratio(0xff00ff00, BLACK), 15.304, "green luminance");
        near(ThemeContrast.ratio(0xff0000ff, BLACK), 2.444, "blue luminance");
        near(ThemeContrast.ratio(0xff0a0a0a, BLACK), 1.060705396709767, "linear branch");
        near(ThemeContrast.ratio(0xff0b0b0b, BLACK), 1.0669307152779832, "power branch");
        check(ThemeContrast.textOn(BLACK) == WHITE, "white text on black");
        check(ThemeContrast.textOn(WHITE) == BLACK, "black text on white");
        check(ThemeContrast.textOn(0xff757575) == WHITE, "below gray switch");
        check(ThemeContrast.textOn(0xff767676) == BLACK, "above gray switch");
        check(ThemeContrast.textOn(0xffff0000) == BLACK, "black text on red");
        check(ThemeContrast.textOn(0xff00ff00) == BLACK, "black text on green");
        check(ThemeContrast.textOn(0xff0000ff) == WHITE, "white text on blue");
        for (int invalid : new int[] {0x00000000, 0x80ffffff, 0xfe123456}) {
            rejects(() -> ThemeContrast.ratio(invalid, BLACK), "invalid foreground accepted");
            rejects(() -> ThemeContrast.ratio(WHITE, invalid), "invalid background accepted");
            rejects(() -> ThemeContrast.textOn(invalid), "invalid textOn background accepted");
        }
        for (int channel = 0; channel <= 255; channel++) {
            int background = BLACK | (channel * 0x010101);
            assertBestText(background);
        }
        for (int background : new int[] {0xffff0000, 0xff00ff00, 0xff0000ff,
                0xff00ffff, 0xffff00ff, 0xffffff00, 0xff713273, 0xff82836f}) {
            assertBestText(background);
        }
        for (int mode : new int[] {1, 2}) {
            UiTokens t = new UiTokens(new Palette(mode, mode == 2));
            check(ThemeContrast.ratio(t.base.ink, t.surface) >= 4.5, "ink on surface " + mode);
            check(ThemeContrast.ratio(t.base.ink, t.base.paper) >= 4.5, "ink on paper " + mode);
            check(ThemeContrast.ratio(t.base.muted, t.surface) >= 4.5, "muted on surface " + mode);
            check(ThemeContrast.ratio(t.base.muted, t.surfaceSoft) >= 4.5, "muted on surfaceSoft " + mode);
            check(ThemeContrast.ratio(t.base.accent, t.surface) >= 4.5, "accent on surface " + mode);
            check(ThemeContrast.ratio(t.base.onAccent, t.base.accent) >= 4.5, "onAccent on accent " + mode);
            check(ThemeContrast.ratio(t.okInk, t.okBg) >= 4.5, "okInk on okBg " + mode);
            check(ThemeContrast.ratio(t.warnInk, t.warnBg) >= 4.5, "warnInk on warnBg " + mode);
            check(ThemeContrast.ratio(t.errInk, t.errBg) >= 4.5, "errInk on errBg " + mode);
        }
        check(UiTokens.MAX_CONTENT_DP == 640, "MAX_CONTENT_DP");
        for (int w : new int[] {320, 360, 412, 640}) {
            check(!UiTokens.constrainWidth(w), "no width clamp at " + w);
        }
        for (int w : new int[] {641, 800, 1024}) {
            check(UiTokens.constrainWidth(w), "width clamp at " + w);
        }
        System.out.println("ThemeContrastTest: " + checks + " checks passed");
    }

    private static void assertBestText(int background) {
        int selected = ThemeContrast.textOn(background);
        check(selected == BLACK || selected == WHITE, "opaque black or white");
        double selectedRatio = ThemeContrast.ratio(selected, background);
        check(selectedRatio >= 4.5, "contrast at least 4.5");
        int other = selected == BLACK ? WHITE : BLACK;
        check(selectedRatio >= ThemeContrast.ratio(other, background), "higher contrast");
    }
}
