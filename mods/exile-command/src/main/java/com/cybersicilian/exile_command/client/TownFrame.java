package com.cybersicilian.exile_command.client;

/** Shared boundaries for the actual terrain, town inspector and both banks of seven tools.
 * Coordinates are scaled GUI pixels. Edges are half open, including fractional mouse positions.
 */
record TownFrame(int width, int height) {
    boolean compact() { return height < 224 || width < 410; }
    int top() { return compact() ? 26 : Math.min(41, 29 + (height - 224) / 25); }
    int bottom() { return height - (compact() ? 24 : height < 330 ? 29 : 35); }
    int side() { return Math.clamp(width * 29 / 100, compact() ? 112 : 140, 320); }
    int map() { return width - side(); }
    int pad() { return compact() ? 5 : Math.clamp(side() / 16, 7, 14); }
    int row() { return compact() ? 14 : Math.clamp((bottom() - top() - 82) / 7, 15, 28); }
    int action() { return bottom() - pad() - (compact() ? 18 : Math.clamp(height / 15, 20, 31)); }
    int firstRow() { return top() + pad() + (compact() ? 24 : 32); }
    int capacity() { return Math.max(1, (action() - firstRow() - 3) / (compact() ? 12 : 15)); }
    int step(int total) {
        int n = Math.clamp(total, 1, capacity());
        return Math.min(row(), (action()-firstRow()-3)/n);
    }
    int item(double x, double y, int total, int offset) {
        if (x < map()+pad() || x >= width-pad() || y < firstRow()) return -1;
        int i = (int) ((y-firstRow())/step(total));
        return i < capacity() && i + offset < total ? i+offset : -1;
    }

    int metric(int n) {
        int budget = Math.min(4 * 105, Math.min(width * 71 / 100, Math.max(224, width * 53 / 100)));
        return width - budget * (4 - n) / 4;
    }
    int extras() { return compact() ? 19 : Math.clamp(width / 18, 22, 42); }
    int col(int i) {
        int bank = width - 8 - 3 * extras();
        return 4 + (i <= 7 ? bank * i / 7 : bank + (i - 7) * extras());
    }
    int tool(double x, double y) {
        if (y < bottom() + 3 || y >= height - 3 || x < col(0)) return -1;
        for (int i = 0; i < 10; i++) if (x < col(i + 1)) return x < col(i + 1) - 2 ? i : -1;
        return -1;
    }
    int fact(double x, double y) {
        if (x < 0 || y < 0 || y >= top() || x >= width) return -1;
        for (int i = 0; i <= 4; i++) if (x < metric(i)) return i;
        return -1;
    }
    boolean primary(double x, double y) {
        return x >= map() + pad() && x < width - pad() && y >= action() && y < bottom() - pad();
    }
    int turnWidth() { return compact() || map()<330 ? 32 : 73; }
    int turnX() { return map()-pad()-turnWidth(); }
    boolean turnButton(double x,double y) {
        return x>=turnX() && x<turnX()+turnWidth() && y>=top()+pad() && y<top()+pad()+18;
    }

    int fitWidth() { return compact() ? 32 : 95; }
    boolean fitButton(double x, double y) {
        return x>=pad() && x<pad()+fitWidth() && y>=top()+pad() && y<top()+pad()+18;
    }

    int layerX() { return pad()+fitWidth()+4; }
    int layerWidth() { return compact()?32:Math.min(101,map()-2*pad()-fitWidth()-returnWidth()-8); }
    boolean layerButton(double x,double y) {
        return x>=layerX() && x<layerX()+layerWidth() && y>=top()+pad() && y<top()+pad()+18;
    }
    int returnX() { return layerX()+layerWidth()+4; }
    int returnWidth() { return compact()?50:94; }
    boolean returnButton(double x,double y) {
        return x>=returnX() && x<returnX()+returnWidth() && y>=top()+pad() && y<top()+pad()+18;
    }

    boolean owns(double x, double y) {
        return x >= 0 && x < width && y >= 0 && y < height && (y < top() || y >= bottom() || x >= map());
    }
}
