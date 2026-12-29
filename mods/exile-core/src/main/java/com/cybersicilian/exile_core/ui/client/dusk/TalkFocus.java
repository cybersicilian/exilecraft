package com.cybersicilian.exile_core.ui.client.dusk;

/** Column-major like the numbered shortcuts. The second column can be one answer shorter. */
final class TalkFocus {
    private TalkFocus() {}

    static int move(int at, int size, int rows, int vertical, int horizontal) {
        if (at < 0) return vertical < 0 ? size - 1 : horizontal > 0 && rows < size ? rows : 0;
        if (horizontal != 0 && rows < size)
            return Math.min(size - 1, at % rows + (horizontal > 0 ? rows : 0));
        return Math.floorMod(at + vertical, size);
    }
}
