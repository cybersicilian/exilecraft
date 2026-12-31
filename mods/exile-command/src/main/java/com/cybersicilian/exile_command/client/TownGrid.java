package com.cybersicilian.exile_command.client;

/** The town ledger has one horizontal ruler for drawing, hover, keyboard focus and click targets.
 * Widths are in GUI pixels. The narrow layout fits the minimum 320-pixel view. */
record TownGrid(int width) {
    static final int PAD = 4, ROW = 18, TOP = 31, HEAD = 18, TABS = 18;
    static final int DETAILS = 35;
    static final int TASKS = 7;

    static TownGrid fit(int screen) {
        return new TownGrid(Math.clamp(screen * 5 / 9, 306, 466) - 2 * PAD);
    }

    // Fit a four-person start at 320 × 180. Preserve the strip and its hit area, then
    // give space back to the world, tab icons and detail rows as the height grows.
    private static final int FOUR = 2 * PAD + HEAD + TABS + 5 * ROW + 4 + TableWindow.STRIP + 2;
    static int ledgerTop(int height) { return Math.clamp(height - FOUR, 12, TOP); }
    int tabHeight(int height) { return height >= TOP + FOUR + 8 ? 26 : TABS; }

    int fixed(int height) {
        return ledgerTop(height) + 2 * PAD + HEAD + tabHeight(height) + ROW + 4;
    }

    int workerDetails(int height, int size) {
        int spare = height - fixed(height) - TableWindow.STRIP - 2 - Math.clamp(size, 1, 4) * ROW;
        return spare >= DETAILS ? DETAILS : spare >= 17 ? 17 : 0;
    }

    // Population, spare beds, morale, watch, treasury and town rank. Identical ruler in Trade.
    int metric(int index) {
        return width * switch (index) {
            case 0 -> 0;
            case 1 -> 14;
            case 2 -> 28;
            case 3 -> 42;
            case 4 -> 56;
            case 5 -> 77;
            default -> 100;
        } / 100;
    }

    int metricAt(int x) {
        if (x < 0 || x >= width) return -1;
        for (int i = 0; i < 6; i++) if (x < metric(i + 1)) return i;
        return -1;
    }

    int outer() { return width + PAD * 2; }
    int left(int screen) { return Math.max(0, screen - outer() - Math.min(8, (screen - outer()) / 2)); }
    // At minimum width give Workers and Stations the space left by Camp and Jobs.
    // Expand towards equal columns once every caption fits.
    private static final int[] NARROW = {0, 31, 66, 101, 147, 178, 213, 248, 298};

    int tab(int i, int n) {
        if (n != NARROW.length - 1 || width >= 384) return width * i / n;
        int spare = width - NARROW[n];
        return NARROW[i] + (i * 48 - NARROW[i]) * spare / (384 - NARROW[n]);
    }

    int tabAt(int x, int n) {
        if (x < 0 || x >= width) return -1;
        for (int i = 0; i < n; i++) if (x < tab(i + 1, n)) return i;
        return -1;
    }

    // The last 32 pixels page the roster. All seven duties stay in view while the person column grows.
    int col() { return Math.min(32, (width - 158) / TASKS); }
    int end() { return width - 32; }
    int duty(int index) { return end() - (TASKS - index) * col(); }
    int mood() { return duty(0) - 27; }
    int activity() { return (mood() + 7) / 2; }
    int dutyAt(int x) { return x < duty(0) || x >= end() ? -1 : (x - duty(0)) / col(); }

    // Needs and work share the identity, activity, mood and locate targets.
    static final int NEEDS = 6;
    int need(int i) { return duty(0) + (end() - duty(0)) * i / NEEDS; }
    int needAt(int x) {
        if (x >= need(0)) for (int i = 0; i < NEEDS; i++) if (x < need(i + 1)) return i;
        return -1;
    }

    // Zones keep the switches, peg and map target next to the row they affect.
    int zone() { return 84 + (width - 298) / 3; }
    int size() { return zone() + 28; }
    int peg() { return size() + 34; }
    int hands() { return peg() + 36; }
    int yieldAt() { return hands() + 27; }
    int tool() { return yieldAt() + 35; }
    int toolWidth() { return width >= 408 ? 46 : width >= 340 ? 20 : 0; }
    int reason() { return tool() + toolWidth(); }
    int locate() { return width - 20; }

    int iconLeft(int number, int count) { return width - 21 * (count - number); }
    int iconAt(int x, int count) {
        int start = iconLeft(0, count);
        return x < start || x >= width ? -1 : (x - start) / 21;
    }
}
