package io.github.seemooner.kaiassistlocal;

final class Palette {
    final boolean dark;
    final int paper, ink, muted, accent, onAccent;

    Palette(int mode, boolean night) {
        dark = mode == 2 || (mode != 1 && night);
        paper = dark ? 0xff101917 : 0xfff5f8f6;
        ink = dark ? 0xffecf6f2 : 0xff142923;
        muted = dark ? 0xffacc2bb : 0xff485f57;
        accent = dark ? 0xff84e4c8 : 0xff07594f;
        onAccent = ThemeContrast.textOn(accent);
    }
}
