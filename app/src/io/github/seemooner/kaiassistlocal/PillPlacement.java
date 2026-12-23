package io.github.seemooner.kaiassistlocal;

final class PillPlacement {
    static int side(int stored) { return stored == 1 || stored == 2 ? stored : 0; }
    static int inset(int stored) { return side(stored) == 0 ? 0 : 24; }
}
