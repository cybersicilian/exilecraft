package com.cybersicilian.exile_command.client;

/** Widths are cumulative stops. The same ruler serves the header, body and pointer. */
record RosterGrid(int width, int height, int notes, int squads) {
    static final int X = 6, TOP = TownGrid.TOP, TABS = 18, Y = TOP + TABS, PAD = 3;
    static final int HEADER = 14, ROW = 15, STANDARD = 454, MINIMUM = 302;
    private static final int[] TROOPS = {0, 68, 109, 142, 194, 237, 272, 302};
    private static final int[] FULL = {0, 96, 152, 216, 308, 380, 420, 454};
    private static final int[] GROUP = {0, 16, 83, 115, 166, 204, 250, 302};
    private static final int[] LARGE = {0, 18, 152, 198, 310, 352, 398, 454};

    static RosterGrid fit(int width, int height, boolean lacking, int squads) {
        return new RosterGrid(Math.clamp(width - 2 * (X + PAD), MINIMUM, STANDARD),
                height, PAD + ROW * (lacking ? 2 : 1), squads);
    }

    int edge(boolean group, int i) {
        int min = group ? GROUP[i] : TROOPS[i];
        int max = group ? LARGE[i] : FULL[i];
        return min + (max - min) * (width - MINIMUM) / (STANDARD - MINIMUM);
    }

    int at(boolean group, double x) {
        if (x < 0 || x >= width) return -1;
        for (int i = 0; i < 7; i++) if (x < edge(group, i + 1)) return i;
        return -1;
    }

    int tab(int i) { return i * (width + PAD * 2) / 4; }
    int squadY() { return Y + notes; }

    int squadRows() {
        if (squads == 0) return 0;
        int room = height - TableWindow.STRIP - squadY() - 2 * HEADER - PAD - 5;
        return Math.min(squads, Math.max(1, room / (2 * ROW)));
    }

    int unitsY() { return squadY() + (squads == 0 ? 1 : HEADER + squadRows() * ROW + 2); }

    int unitRows() {
        return Math.max(1, (height - TableWindow.STRIP - unitsY() - HEADER - PAD - 2) / ROW);
    }

    int bottom(int size) { return unitsY() + HEADER + Math.clamp(size, 1, unitRows()) * ROW + PAD; }
}
