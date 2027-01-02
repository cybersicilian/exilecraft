package com.cybersicilian.exile_core.inventory.client;
import com.cybersicilian.exile_core.ui.client.PanelGrid;

/** The name stays centred. Both controls use symbols when the longer label would crowd the name. */
record PlateLayout(int x, int y, int width, int tabWidth, boolean labels) {
    static final int HEIGHT = PanelGrid.PLATE_HEIGHT, PAD = 8, GEM = 8;
    private static final int GAP = 1, ICON = 24, RAISE = PanelGrid.PLATE_RAISE;

    static int nameRoom(int width, int gem) {
        return Math.max(0, width - 2 * (ICON + GAP + PAD) - gem);
    }

    static PlateLayout fit(int left, int top, int width, int name, int gem, int longest) {
        int plate = name + 2 * PAD + gem;
        int room = (width - plate) / 2 - GAP;
        int label = longest + 14;
        boolean labels = label <= room;
        return new PlateLayout(left + (width - plate) / 2, Math.max(0, top - RAISE),
                plate, labels ? label : ICON, labels);
    }

    int tabX(boolean left) { return left ? x - GAP - tabWidth : x + width + GAP; }
}
