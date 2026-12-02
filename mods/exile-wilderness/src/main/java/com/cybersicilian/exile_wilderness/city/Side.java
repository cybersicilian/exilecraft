package com.cybersicilian.exile_wilderness.city;

/** A horizontal direction in a city's local frame: x right (east), z forward (south), as Minecraft's axes. */
public enum Side {
    NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);

    public final int dx;
    public final int dz;

    Side(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public Side opposite() {
        return values()[(ordinal() + 2) % 4];
    }

    public Side clockwise() {
        return values()[(ordinal() + 1) % 4];
    }

    public boolean alongX() {
        return dz != 0;
    }

    /** The side that points from (0, 0) most nearly toward (dx, dz). */
    public static Side toward(int dx, int dz) {
        if (Math.abs(dx) > Math.abs(dz)) {
            return dx > 0 ? EAST : WEST;
        }
        return dz > 0 ? SOUTH : NORTH;
    }
}
