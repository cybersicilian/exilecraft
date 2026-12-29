package com.cybersicilian.exile_core.ui.client.dusk;

import net.minecraft.client.gui.GuiGraphics;

/** Small two-ink marks for item pages. # is the body and + the highlight, aligned to the GUI pixel grid. */
public enum CardGlyph {
    DETAILS(Dusk.GILT, Dusk.TEXT,
            "..++++++...",
            "..+####++..",
            "..+#...#+..",
            "..+#####++.",
            "..+#...##+.",
            "..+######+.",
            "..+#....#+.",
            "..+######+.",
            "..+#..###+.",
            "..+######+.",
            "..++++++++."),
    LOAF(Dusk.CALORIES, Dusk.GILT_HI,
            "...........",
            "...........",
            "...+++++...",
            ".++#++#+++.",
            "+##+##+###+",
            "+##+##+####",
            "+##########",
            ".#########.",
            "..#######..",
            "...........",
            "..........."),
    STALL(0xE17757, Dusk.TEXT,
            "..+++++++..",
            ".#########.",
            ".##++#++##.",
            "###++#++###",
            "##.++.++.##",
            ".+.......+.",
            ".+....##.+.",
            ".+++++++++.",
            ".#########.",
            ".#########.",
            ".+++++++++."),
    BARS(0x7BC7B4, Dusk.GILT_HI,
            "...........",
            "........++.",
            "........##.",
            "........##.",
            ".....++.##.",
            ".....##.##.",
            "..++.##.##.",
            "..##.##.##.",
            "..##.##.##.",
            "...........",
            ".++++++++++"),
    FLASK(0xA18CF5, 0xB9ECFA,
            "...+++++...",
            "....+.+....",
            "....+.+....",
            "....+.+....",
            "...+...+...",
            "..+....#+..",
            "..+#####+..",
            ".+##+####+.",
            ".+#####+#+.",
            "+#########+",
            ".+++++++++.");

    public static final int SIZE = 11;
    private final int[] body = new int[SIZE], highlight = new int[SIZE];
    private final int ink, light;

    CardGlyph(int ink, int light, String... rows) {
        this.ink = DuskArt.opaque(ink);
        this.light = DuskArt.opaque(light);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                char pixel = rows[y].charAt(x);
                if (pixel == '#') body[y] |= 1 << x;
                if (pixel == '+') highlight[y] |= 1 << x;
            }
        }
    }

    void draw(GuiGraphics g, int x, int y) {
        DuskArt.bitmap(g, x, y, body, SIZE, SIZE, ink);
        DuskArt.bitmap(g, x, y, highlight, SIZE, SIZE, light);
    }
}
