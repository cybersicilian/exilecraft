package com.cybersicilian.exile_legends.realm.client;

/** All measures in scaled Minecraft GUI pixels, including the compact 320 × 180 viewport. */
record CouncilLayout(int x, int y, int width, int height) {
    static CouncilLayout fit(int w, int h) {
        int width = Math.min(560, w - 8), height = Math.min(312, h - 8);
        return new CouncilLayout((w - width) / 2, (h - height) / 2, width, height);
    }

    int left() { return x + 7; }
    int right() { return x + width - 7; }
    int inner() { return right() - left(); }
    int split() { return left() + inner() * 50 / 100; }
    int body() { return y + 47; }
    int footer() { return y + height - 25; }
    int rowHeight() { return height < 208 ? 16 : 19; }
    int rows() { return Math.max(1, (footer() - body() - 3) / rowHeight()); }
    int detailX(boolean review) { return review ? left() : split() + 3; }
    int detailY(boolean review) { return review ? y + 28 : body(); }
    int detailWidth(boolean review) { return right() - detailX(review); }
    int detailLines(boolean review, int line) { return Math.max(1, (footer() - detailY(review) - 27) / line); }

    CouncilLayout compact(int entries, int detailHeight) {
        int rows = Math.clamp(entries, 1, rows());
        int needed = 47 + 25 + Math.max(rows * rowHeight() + 4, detailHeight + 27);
        int h = Math.min(height, Math.max(168, needed));
        return new CouncilLayout(x, y + (height - h) / 2, width, h);
    }

    static int reveal(int top, int focus, int capacity, int count) {
        return Math.clamp(Math.clamp(top, focus - capacity + 1, focus), 0, Math.max(0, count - capacity));
    }
}
