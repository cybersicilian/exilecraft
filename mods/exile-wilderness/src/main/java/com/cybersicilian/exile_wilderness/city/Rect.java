package com.cybersicilian.exile_wilderness.city;

/** An inclusive rectangle of cells in a city's local frame. */
public record Rect(int x0, int z0, int x1, int z1) {
    public Rect {
        if (x1 < x0 || z1 < z0) {
            throw new IllegalArgumentException("empty rect " + x0 + "," + z0 + ".." + x1 + "," + z1);
        }
    }

    /** The rect of width w (along x) and depth d (along z) whose front edge (the side facing the street) is centred
     * on (fx, fz) and which runs away from the street, opposite to {@code front}. */
    public static Rect fronting(int fx, int fz, Side front, int w, int d) {
        int half = (w - 1) / 2;
        return switch (front) {
            case SOUTH -> new Rect(fx - half, fz - d + 1, fx - half + w - 1, fz);
            case NORTH -> new Rect(fx - half, fz, fx - half + w - 1, fz + d - 1);
            case EAST -> new Rect(fx - d + 1, fz - half, fx, fz - half + w - 1);
            case WEST -> new Rect(fx, fz - half, fx + d - 1, fz - half + w - 1);
        };
    }

    public static Rect centred(int cx, int cz, int w, int d) {
        return new Rect(cx - (w - 1) / 2, cz - (d - 1) / 2, cx - (w - 1) / 2 + w - 1, cz - (d - 1) / 2 + d - 1);
    }

    public int w() {
        return x1 - x0 + 1;
    }

    public int d() {
        return z1 - z0 + 1;
    }

    public int area() {
        return w() * d();
    }

    public int cx() {
        return (x0 + x1) / 2;
    }

    public int cz() {
        return (z0 + z1) / 2;
    }

    public boolean contains(int x, int z) {
        return x >= x0 && x <= x1 && z >= z0 && z <= z1;
    }

    public boolean intersects(Rect o) {
        return x0 <= o.x1 && o.x0 <= x1 && z0 <= o.z1 && o.z0 <= z1;
    }

    /** Shrunk by n on every side, or null when nothing is left. */
    public Rect inset(int n) {
        return x1 - x0 < 2 * n || z1 - z0 < 2 * n ? null : new Rect(x0 + n, z0 + n, x1 - n, z1 - n);
    }

    public Rect grow(int n) {
        return new Rect(x0 - n, z0 - n, x1 + n, z1 + n);
    }

    /** Whether (x, z) lies on this rect's outer ring of cells. */
    public boolean edge(int x, int z) {
        return contains(x, z) && (x == x0 || x == x1 || z == z0 || z == z1);
    }

    /** Length along a side's edge: width for north and south, depth for east and west. */
    public int along(Side s) {
        return s.alongX() ? w() : d();
    }
}
