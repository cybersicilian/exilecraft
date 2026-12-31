package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.DistrictKind;

/**
 * One little seal for each plot, repeated at the same scale beside its name in every view.
 * The item identifies the use. The seal distinguishes neighbours even on a monochrome map.
 */
record ZoneMark(int color, int shape) {
    static final int INK = 0xFF121419;
    // Five-pixel silhouettes. Rows are bits, leftmost pixel first.
    private static final int[][] SIGNS = {
            {4, 14, 31, 14, 4},      // diamond
            {17, 17, 21, 21, 21},    // palisade
            {31, 17, 17, 17, 31},    // field
            {4, 4, 31, 4, 4},        // crossing
            {4, 14, 27, 17, 0},      // roof
            {17, 10, 4, 10, 17}      // saltire
    };

    /** Start from the permanent id. Reuse a seal only after the neighbours have used every shape. */
    static ZoneMark choose(DistrictKind kind, int id, int occupied) {
        int shape = Math.floorMod(id - 1, SIGNS.length);
        // Prefer a different shape AND value from neighbours. Six signs share three tones.
        for (int i = 0; i < SIGNS.length && (occupied & (0b1001 << (shape % 3))) != 0; i++)
            shape = (shape + 1) % SIGNS.length;
        for (int i = 0; i < SIGNS.length && (occupied & (1 << shape)) != 0; i++)
            shape = (shape + 1) % SIGNS.length;
        int c = switch (shape % 3) {
            case 1 -> kind.rgb + (((0xFFFFFF - kind.rgb) & 0xFEFEFE) >>> 1);
            case 2 -> kind.rgb - ((kind.rgb & 0xF8F8F8) >>> 3);
            default -> kind.rgb;
        };
        return new ZoneMark(0xFF000000 | c, shape);
    }

    @FunctionalInterface
    interface Rect {
        void fill(int left, int top, int right, int bottom, int color);
    }

    /** Nine GUI pixels, including a dark keyline that holds on both grass and snow. */
    void draw(Rect out, int cx, int cy) {
        out.fill(cx - 4, cy - 4, cx + 5, cy + 5, INK);
        out.fill(cx - 3, cy - 3, cx + 4, cy + 4, color);
        symbol(out, cx, cy, INK);
    }

    /** Keep the cut of the seal at its native pixel size, including on the land. */
    void symbol(Rect out, int cx, int cy, int ink) {
        int y = cy - 2;
        for (int bits : SIGNS[shape]) {
            while (bits != 0) {
                int from = Integer.numberOfTrailingZeros(bits);
                int to = from + Integer.numberOfTrailingZeros(~(bits >>> from));
                out.fill(cx - 2 + from, y, cx - 2 + to, y + 1, ink);
                bits &= -1 << to;
            }
            y++;
        }
    }
}
