package io.github.seemooner.kaiassistlocal;

/** WCAG contrast for opaque ARGB colors. */
public final class ThemeContrast {
    private static final int BLACK = 0xff000000;
    private static final int WHITE = 0xffffffff;

    private ThemeContrast() {}

    public static double ratio(int foreground, int background) {
        double first = luminance(foreground);
        double second = luminance(background);
        return (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
    }

    public static int textOn(int background) {
        double adjusted = luminance(background) + 0.05;
        double blackContrast = adjusted / 0.05;
        double whiteContrast = 1.05 / adjusted;
        return blackContrast >= whiteContrast ? BLACK : WHITE;
    }

    private static double luminance(int argb) {
        if ((argb >>> 24) != 0xff) {
            throw new IllegalArgumentException("Expected opaque ARGB color");
        }
        return 0.2126 * linear((argb >>> 16) & 0xff)
                + 0.7152 * linear((argb >>> 8) & 0xff)
                + 0.0722 * linear(argb & 0xff);
    }

    private static double linear(int channel) {
        double srgb = channel / 255.0;
        if (srgb <= 0.04045) return srgb / 12.92;
        return Math.pow((srgb + 0.055) / 1.055, 2.4);
    }
}
