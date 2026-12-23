package io.github.seemooner.kaiassistlocal;

public final class PaletteTest {
    public static void main(String[] args) {
        for (boolean night : new boolean[]{false,true}) {
            for (int mode : new int[]{0,1,2,99}) {
                Palette p = new Palette(mode,night);
                assert p.dark == (mode == 1 ? false : mode == 2 ? true : night);
                for (int color : new int[]{p.ink,p.muted,p.accent})
                    assert ThemeContrast.ratio(color,p.paper) >= 4.5;
                assert ThemeContrast.ratio(p.onAccent,p.accent) >= 4.5;
            }
        }
        System.out.println("Palette modes and text contrast passed");
    }
}
