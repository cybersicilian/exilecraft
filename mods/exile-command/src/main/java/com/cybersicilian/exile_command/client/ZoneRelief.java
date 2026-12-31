package com.cybersicilian.exile_command.client;

/**
 * Project a field over the ground. Sample the same sixteen columns at both sides of a boundary.
 * The lower surface of each quarter rejects fences and leaves room for trunks. The middle pair
 * of quarters rejects an isolated crown or pit. Keep local detail on slopes and small steps.
 * This is a drawing height only. The brush and every order continue to target actual blocks.
 */
final class ZoneRelief {
    interface Height { int at(int x, int z); }
    static final int UNKNOWN = Integer.MAX_VALUE;

    private final Height height;
    ZoneRelief(Height height) { this.height = height; }

    double at(int x, int z) {
        int a = height.at(x - 1, z - 1), b = height.at(x, z - 1);
        int c = height.at(x - 1, z), d = height.at(x, z);
        int local = Math.min(Math.min(a, b), Math.min(c, d));
        if (local == UNKNOWN) return Double.NaN;
        if (Math.max(Math.max(a, b), Math.max(c, d)) == UNKNOWN) return local;
        int nw = floor(a, x - 1, z - 1, -1, -1), ne = floor(b, x, z - 1, 1, -1);
        int sw = floor(c, x - 1, z, -1, 1), se = floor(d, x, z, 1, 1);
        double low = Math.min(Math.min(nw, ne), Math.min(sw, se));
        double high = Math.max(Math.max(nw, ne), Math.max(sw, se));
        double middle = (nw + ne + sw + se - low - high) / 2;
        double near = (a + b + c + d) * 0.25;
        if (high - low <= 1 && near - middle > 2) return middle;
        // The quarter minima sit half a step below a regular incline. Retain its centre.
        return middle + Math.clamp(near - middle, -1.0, 1.0) * 0.65;
    }

    private int floor(int centre, int x, int z, int sx, int sz) {
        return Math.min(Math.min(centre, height.at(x + sx, z)),
                Math.min(height.at(x, z + sz), height.at(x + sx, z + sz)));
    }
}
