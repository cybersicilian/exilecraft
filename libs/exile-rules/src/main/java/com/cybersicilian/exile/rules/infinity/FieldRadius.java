package com.cybersicilian.exile.rules.infinity;

/** The marked settings of an Infinity field's range dial, in blocks. */
public final class FieldRadius {
    public static final int MIN = 8;
    public static final int MAX = 64;
    private static final int STEP = 8;

    private FieldRadius() {}

    public static int read(int saved) {
        return saved >= MIN && saved <= MAX && saved % STEP == 0 ? saved : MIN;
    }

    public static int next(int current) {
        int radius = read(current);
        return radius == MAX ? MIN : radius + STEP;
    }

    public static boolean contains(int radius, long dx, long dy, long dz) {
        int r = read(radius);
        return dx >= -r && dx <= r && dy >= -r && dy <= r && dz >= -r && dz <= r
                && dx * dx + dy * dy + dz * dz <= r * r;
    }
}
