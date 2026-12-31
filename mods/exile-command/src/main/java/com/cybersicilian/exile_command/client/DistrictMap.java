package com.cybersicilian.exile_command.client;

import java.util.List;

/** North at the top. Rendering, district selection, scale and zoom use the same block grid. */
record DistrictMap(Frame box, double cx, double cz, double step, double base) {
    record Frame(int left, int top, int right, int bottom, boolean folded) {
        static final int LINE = TownGrid.ROW, WORLD = 74, FIND = 59, FIT = 34;

        static Frame fit(int width, int height) {
            int limit = TownGrid.fit(width).left(width);
            boolean fold = limit < 260;
            return new Frame(5, TownGrid.TOP, (fold ? width : limit) - 5,
                    height - TableWindow.STRIP - 3, fold);
        }

        int width() { return right - left; }
        int north() { return top + LINE + 2; }
        int south() { return bottom - LINE - 2; }
        int height() { return south() - north(); }
        int world() { return right - WORLD - 2; }
        int find() { return right - FIND - 2; }
        int fitButton() { return world() - FIT - 2; }
        boolean contains(double x, double y) { return x >= left && x < right && y >= top && y < bottom; }
        boolean land(double x, double y) { return contains(x, y) && y >= north() && y < south(); }
        boolean world(double x, double y) { return contains(x,y) && y < north() && x >= world(); }
        boolean fitButton(double x, double y) {
            return contains(x,y) && y < north() && x >= fitButton() && x < world();
        }
        boolean find(double x, double y) { return contains(x,y) && y >= south() && x >= find(); }

        MapCaptions space(int width, int height) {
            var room = new MapCaptions(width, height);
            room.reserve(0, 0, width, north());
            room.reserve(0, south(), width, height - south());
            room.reserve(0, 0, left, height);
            room.reserve(right, 0, width - right, height);
            return room;
        }
    }

    /** Include the charter or command post as a landmark, even if there is no nearby district. */
    static DistrictMap fit(Frame box, List<ZoneShape> plots, int postX, int postZ) {
        int left = postX, right = postX + 1, top = postZ, bottom = postZ + 1;
        for (var plot : plots) for (var side : plot.sides()) {
            left = Math.min(left, side.x());
            right = Math.max(right, side.x());
            top = Math.min(top, side.z());
            bottom = Math.max(bottom, side.z());
        }
        double scale = Math.min(Math.max(1, box.width() - 34) / ((double) right - left),
                Math.max(1, box.height() - 18) / ((double) bottom - top));
        scale = Math.min(16, scale);
        return new DistrictMap(box, (left + (double) right) / 2, (top + (double) bottom) / 2, scale, scale);
    }

    double x(double block) { return (box.left + box.right) * .5 + (block - cx) * step; }
    double y(double block) { return (box.north() + box.south()) * .5 + (block - cz) * step; }
    double worldX(double screen) { return cx + (screen - (box.left + box.right) * .5) / step; }
    double worldZ(double screen) { return cz + (screen - (box.north() + box.south()) * .5) / step; }
    ZoneMesh.Point corner(int x, int z) { return new ZoneMesh.Point(x(x), y(z)); }
    boolean zoomed() { return step > base; }

    DistrictMap zoom(double x, double y, double scroll, DistrictMap whole) {
        if (!box.land(x, y) || scroll == 0) return this;
        double next = Math.clamp(scroll > 0 ? step * 1.5 : step / 1.5, base, Math.min(36, base * 16));
        if (next < base * 1.001) return whole;
        if (next == step) return this;
        double px = worldX(x), pz = worldZ(y);
        return new DistrictMap(box, px + (cx - px) * step / next, pz + (cz - pz) * step / next, next, base);
    }

    /** Constrain drag distance so the original centre can never be lost entirely. */
    DistrictMap drag(double dx, double dy, DistrictMap whole) {
        if (!zoomed()) return this;
        double rx = box.width() * .5 * (1 / base - 1 / step);
        double rz = box.height() * .5 * (1 / base - 1 / step);
        return new DistrictMap(box, Math.clamp(cx - dx / step, whole.cx - rx, whole.cx + rx),
                Math.clamp(cz - dy / step, whole.cz - rz, whole.cz + rz), step, base);
    }

    /** Use a power-of-two grid wide enough for the rulings to stay distinct at town scale. */
    int interval() {
        int blocks = 1;
        while (blocks < 1 << 26 && blocks * step < 13) blocks *= 2;
        return blocks;
    }
}
