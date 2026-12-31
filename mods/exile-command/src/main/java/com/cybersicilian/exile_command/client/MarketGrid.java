package com.cybersicilian.exile_command.client;

/** Same name column on Goods and Trade. Number columns align to their right edge, regardless of scale. */
record MarketGrid(int width) {
    private int extra() { return width - 298; }
    int nameEnd() { return 82 + extra() / 3; }
    int makeEnd() { return nameEnd() + 31 + extra() / 12; }
    int needEnd() { return makeEnd() + 33 + extra() / 12; }
    int stockEnd() { return needEnd() + 32 + extra() / 12; }
    int next() { return stockEnd() + 29 + extra() / 12; }

    int target() { return nameEnd() + 34 + extra() / 12; }
    int keep() { return target() + 36 + extra() / 12; }
    int cover() { return keep() + 46 + extra() / 6; }
    int flow() { return cover() + 40 + extra() / 8; }

    enum Action { NAME, RAISE, LOWER, COVER, DETAILS }

    Action action(int dx, int button) {
        if (dx < 0 || dx >= width || button < 0 || button > 1) return Action.DETAILS;
        if (dx < nameEnd() && button == 0) return Action.NAME;
        if (dx >= keep() && dx < cover()) return button == 0 ? Action.RAISE : Action.LOWER;
        if (dx >= cover() && dx < flow() && button == 0) return Action.COVER;
        return Action.DETAILS;
    }
}
