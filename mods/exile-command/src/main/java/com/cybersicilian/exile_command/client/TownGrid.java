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

    int outer() { return width + PAD * 2; }
    int left(int screen) { return Math.max(0, screen - outer() - Math.min(8, (screen - outer()) / 2)); }
    int tab(int i, int n) { return width * i / n; }
    int tabAt(int x, int n) {
        if (x < 0 || x >= width) return -1;
        return ((x + 1) * n - 1) / width;
    }

    // The last 32 pixels page the roster. All seven duties stay in view while the person column grows.
    int col() { return Math.min(32, (width - 158) / TASKS); }
    int end() { return width - 32; }
    int duty(int index) { return end() - (TASKS - index) * col(); }
    int mood() { return duty(0) - 27; }
    int activity() { return (mood() + 7) / 2; }
    int dutyAt(int x) { return x < duty(0) || x >= end() ? -1 : (x - duty(0)) / col(); }

    // Zones keep the switches, peg and map target next to the row they affect.
    int zone() { return 84 + (width - 298) / 3; }
    int size() { return zone() + 28; }
    int peg() { return size() + 34; }
    int hands() { return peg() + 36; }
    int yieldAt() { return hands() + 27; }
    int reason() { return yieldAt() + 35; }
    int locate() { return width - 20; }

    int iconLeft(int number, int count) { return width - 21 * (count - number); }
    int iconAt(int x, int count) {
        int start = iconLeft(0, count);
        return x < start || x >= width ? -1 : (x - start) / 21;
    }
}
