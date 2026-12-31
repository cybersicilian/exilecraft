package com.cybersicilian.exile_legends.realm.client;

/** All measures in scaled Minecraft GUI pixels, including the compact 320 × 180 viewport. */
record CouncilLayout(int x, int y, int width, int height, int rowHeight) {
    static CouncilLayout fit(int w, int h) {
        int width = Math.min(824, w - Math.clamp((w - 520) / 6, 8, 48));
        int height = Math.min(432, h - 8);
        int row = width >= 540 && height >= 248 ? 28 : height < 208 ? 16 : height < 246 ? 19 : 23;
        return new CouncilLayout((w - width) / 2, (h - height) / 2, width, height, row);
    }

    boolean roomy() { return width >= 540 && height >= 248; }
    int left() { return x + (roomy() ? 12 : 7); }
    int right() { return x + width - (left() - x); }
    int inner() { return right() - left(); }
    int split() { return left() + Math.max(149, inner() * (roomy() ? 51 : 46) / 100); }
    int tab(int index, int count) { return left() + inner() * index / count; }
    int markerWidth() { return roomy() ? 18 : 13; }
    int entryWidth() { return split() - left() - 3; }
    int captionWidth() { return entryWidth() - markerWidth() - 5; }
    /** A long metric moves below its label instead of crowding out the town name. */
    int figureWidth() { return Math.min(entryWidth() * 41 / 100, captionWidth() - 79); }
    boolean sameLine(int name, int figure) {
        return figure <= figureWidth() && name + (figure == 0 ? 0 : figure + 5) <= captionWidth();
    }
    int tabY() { return y + (roomy() ? 33 : 24); }
    int tabHeight() { return roomy() ? 24 : 18; }
    int body() { return tabY() + tabHeight() + (roomy() ? 7 : 5); }
    int footer() { return y + height - (roomy() ? 37 : 25); }
    int actionHeight() { return roomy() ? 26 : 18; }
    int pager() { return roomy() ? 58 : 23; }
    int rows() { return Math.max(1, (footer() - body() - 3) / rowHeight()); }
    int detailX(boolean review) { return review ? left() : split() + 3; }
    int detailY(boolean review) { return review ? tabY() + 4 : body(); }
    int detailWidth(boolean review) { return right() - detailX(review); }
    int detailPad() { return roomy() ? 11 : 6; }
    int textWidth(boolean review) { return detailWidth(review) - detailPad() * 2; }
    int detailLines(boolean review, int line) {
        return Math.max(1, (footer() - detailY(review) - (roomy() ? 34 : 27)) / line);
    }

    /** Do not reserve a pager if the whole receipt fits in the space it would occupy. */
    int textRows(boolean review, int line, int count) {
        int available = footer() - detailY(review) - 3 - detailPad() * 2;
        int singlePage = Math.max(1, available / line);
        return count <= singlePage ? singlePage : detailLines(review, line);
    }

    /** A long title can take two lines, plus the server's figure below it. Hit targets use the same measure. */
    CouncilLayout withLines(int lines) {
        int row = Math.max(rowHeight, Math.clamp(lines, 1, 3) * 10 + 2);
        return new CouncilLayout(x, y, width, height, row);
    }

    CouncilLayout compact(int entries, int detailHeight) {
        int rows = Math.clamp(entries, 1, rows());
        int margin = height - (footer() - body());
        int needed = margin + Math.max(rows * rowHeight() + 4, detailHeight + (roomy() ? 34 : 27));
        int h = Math.min(height, Math.max(roomy() ? 248 : 168, needed));
        return new CouncilLayout(x, y + (height - h) / 2, width, h, rowHeight);
    }

    static int reveal(int top, int focus, int capacity, int count) {
        return Math.clamp(Math.clamp(top, focus - capacity + 1, focus), 0, Math.max(0, count - capacity));
    }
}
