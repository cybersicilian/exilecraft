package com.cybersicilian.exile_command.role.growth;

/**
 * The hall a cavern hub carves round its buildings (#2662, docs/cavern-towns.md § The site): about {@link #ACROSS}
 * blocks across and 40 high, made the way Thanok's Hearth is ({@code exile_wilderness:hollow}, its geometry
 * {@code HollowShape}) at about a tenth of its size, so it reads as a cave that was always there, opened up. A
 * superellipsoid round ({@code x}, {@link #WALL} over the floor, {@code z}), straight-sided down to a flat floor, whose
 * last {@link #EDGE} blocks blend into rock roughened by a crag noise, so its walls are broken, not turned. Free of
 * Minecraft, so a test can read it; {@link CavernPiece} lays it chunk by chunk.
 *
 * <p>Exile Command does not depend on Exile Wilderness, so the shape is restated here rather than shared; if a third
 * consumer wants it, {@code HollowShape} belongs in a shared library both read.
 */
public record HubHollow(int x, int floor, int z, long seed) {
    /** The superellipsoid's radius and its dome's height over {@link #WALL}; the open hall is about 0.83 of them. */
    static final int RADIUS = 72, HEIGHT = 36;
    /** Blocks of straight wall over the floor before the dome turns in, so buildings at the edge stand clear. */
    static final int WALL = 8;
    /** As {@code HollowShape}: 3 flattens the crown and steepens the walls; the last EDGE blocks blend into the rock. */
    static final double SQUARENESS = 3.0, EDGE = 6.0;
    /** How far the crag noise moves the rock's density either way, and the size of its lattice in blocks. */
    static final double ROUGH = 0.6;
    static final int CRAG = 8;
    /** The open hall across, about. */
    static final int ACROSS = 120;
    /** The great lamps: one every this many blocks inside {@link #LAMP_REACH} of the radius, hung this far under the roof. */
    static final int LAMP_EVERY = 16, LAMP_DROP = 3;
    static final double LAMP_REACH = 0.6;

    /** The highest block the hall can open. */
    int top() {
        return floor + WALL + HEIGHT;
    }

    /** The rock's density at a block: positive is rock, under 0 is open hall. Below the floor it is always rock. */
    double density(int bx, int by, int bz) {
        double rock = 1.0 + ROUGH * crag(bx, by, bz);
        if (by < floor || Math.abs(bx - x) > RADIUS || Math.abs(bz - z) > RADIUS) return rock;
        double h = Math.hypot(bx - x, bz - z) / RADIUS;
        double t = Math.max(0, by - floor - WALL) / (double) HEIGHT;
        double d = Math.pow(Math.pow(h, SQUARENESS) + Math.pow(t, SQUARENESS), 1.0 / SQUARENESS);
        double carve = (d - 1.0) * Math.min(RADIUS, HEIGHT) / EDGE;
        return carve < 0 ? rock + carve : rock;
    }

    boolean open(int bx, int by, int bz) {
        return density(bx, by, bz) < 0;
    }

    /** Inside the shape at all (its shell included): where water and lava are sealed against the hall. */
    boolean shell(int bx, int by, int bz) {
        if (by < floor - 1 || Math.abs(bx - x) > RADIUS || Math.abs(bz - z) > RADIUS) return false;
        double h = Math.hypot(bx - x, bz - z) / RADIUS, t = Math.max(0, by - floor - WALL) / (double) HEIGHT;
        return Math.pow(h, SQUARENESS) + Math.pow(t, SQUARENESS) < 1.0;
    }

    /** The highest open block of a column, or {@code floor - 1} where the hall does not reach it. */
    int roof(int bx, int bz) {
        for (int y = top(); y >= floor; y--) if (open(bx, y, bz)) return y;
        return floor - 1;
    }

    /** The great lamps' spots (the light itself), on a grid round the middle, each hung under the roof over open floor. */
    java.util.List<int[]> lamps() {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        int reach = (int) (RADIUS * LAMP_REACH);
        for (int dx = -reach; dx <= reach; dx += LAMP_EVERY) {
            for (int dz = -reach; dz <= reach; dz += LAMP_EVERY) {
                if (Math.hypot(dx, dz) > reach) continue;
                int r = roof(x + dx, z + dz);
                if (r - LAMP_DROP > floor + 4) out.add(new int[] {x + dx, r - LAMP_DROP, z + dz});
            }
        }
        return out;
    }

    /** Value noise in -1..1 on a {@link #CRAG}-block lattice, smoothly interpolated: the crags of the walls. */
    double crag(int bx, int by, int bz) {
        int gx = Math.floorDiv(bx, CRAG), gy = Math.floorDiv(by, CRAG), gz = Math.floorDiv(bz, CRAG);
        double fx = smooth((bx - gx * CRAG) / (double) CRAG), fy = smooth((by - gy * CRAG) / (double) CRAG),
                fz = smooth((bz - gz * CRAG) / (double) CRAG);
        double v = 0;
        for (int i = 0; i < 8; i++) {
            int ox = i & 1, oy = i >> 1 & 1, oz = i >> 2 & 1;
            double w = (ox == 1 ? fx : 1 - fx) * (oy == 1 ? fy : 1 - fy) * (oz == 1 ? fz : 1 - fz);
            v += w * lattice(gx + ox, gy + oy, gz + oz);
        }
        return v;
    }

    private static double smooth(double f) {
        return f * f * (3 - 2 * f);
    }

    private double lattice(int gx, int gy, int gz) {
        long h = seed ^ gx * 0x9E3779B97F4A7C15L ^ gy * 0xC2B2AE3D27D4EB4FL ^ gz * 0x165667B19E3779F9L;
        h = (h ^ h >>> 33) * 0xFF51AFD7ED558CCDL;
        h = (h ^ h >>> 33) * 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) / (double) (1L << 53) * 2 - 1;
    }
}
