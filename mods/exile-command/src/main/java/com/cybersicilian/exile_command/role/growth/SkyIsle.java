package com.cybersicilian.exile_command.role.growth;

/**
 * The floating isle a sky settlement stands on (#3589, docs/sky-cities.md § The isle): a level table of ground fitted
 * round the town, on a rounded underside. Pure, so generation and its test read the same shape.
 *
 * <ul>
 *   <li><b>Outline</b>: an ellipse of semi-axes {@code a} and {@code b}, pushed out (never in) by two angular waves
 *   into capes, up to {@link #CAPES} of its radius. Every ray from the centre leaves it once, so it is one piece, and
 *   everything inside the plain ellipse is ground.</li>
 *   <li><b>Top</b>: level, its top block at {@code floor - 1}: the town's lots and streets need no groundwork.</li>
 *   <li><b>Underside</b>: {@link #RIM} blocks at the edge, deepening to about {@code depth} under the middle, hung
 *   with lobes by a smooth noise ({@link #thickness}).</li>
 * </ul>
 *
 * It is Exile Command's own, simpler shape (a town's table, no lakes, pads or islets); the wild islands'
 * {@code IslandShape} is Exile Wilderness's, which this mod does not build against.
 */
public record SkyIsle(int cx, int cz, int a, int b, int floor, int depth, long seed) {
    /** The underside's thickness at the rim, and the soil under the top block. */
    static final int RIM = 3, SOIL = 3;
    /** How far the capes push the outline past the ellipse, as a share of its radius. */
    static final double CAPES = 0.16;
    /** The lobes' lattice, in blocks, and how much they add to or take from the underside. */
    static final int LOBE = 12;
    static final double LOBES = 0.5;

    /** The isle round a town's box ({@code minX..maxX}, {@code minZ..maxZ}): its corners inside with {@code margin} to spare, at least {@code least} each way. */
    static SkyIsle fit(int minX, int minZ, int maxX, int maxZ, int margin, int least, int floor, int depth, long seed) {
        int a = Math.max(least, (int) Math.ceil((maxX - minX + 1) / 2.0 * Math.sqrt(2)) + margin);
        int b = Math.max(least, (int) Math.ceil((maxZ - minZ + 1) / 2.0 * Math.sqrt(2)) + margin);
        return new SkyIsle((minX + maxX) / 2, (minZ + maxZ) / 2, a, b, floor, depth, seed);
    }

    /** How far out a column is: 0 at the centre, 1 at the rim, more off the isle. */
    double out(int x, int z) {
        double dx = (x - cx) / (double) a, dz = (z - cz) / (double) b, r = Math.hypot(dx, dz);
        return r == 0 ? 0 : r / edge(Math.atan2(dz, dx));
    }

    /** The outline along a heading, as a multiple of the ellipse's radius: 1 to 1 + {@link #CAPES}. */
    double edge(double angle) {
        double p1 = (seed & 0xFFFF) / 65536.0 * 2 * Math.PI, p2 = (seed >>> 16 & 0xFFFF) / 65536.0 * 2 * Math.PI;
        return 1 + CAPES * (0.625 * (0.5 + 0.5 * Math.sin(3 * angle + p1)) + 0.375 * (0.5 + 0.5 * Math.sin(7 * angle + p2)));
    }

    /** Whether the isle has ground in this column. */
    boolean on(int x, int z) {
        return out(x, z) <= 1;
    }

    /** How many blocks of isle the column holds, from its top block down; 0 off the isle. */
    int thickness(int x, int z) {
        double q = out(x, z);
        if (q > 1) return 0;
        double body = Math.pow(1 - q * q, 0.6);
        return RIM + (int) Math.round(depth * body * (1 - LOBES / 2 + LOBES * noise(x, z, LOBE, seed)));
    }

    /** The lowest block of the column, or {@link Integer#MAX_VALUE} off the isle. Its top block is {@code floor - 1}. */
    int bottom(int x, int z) {
        int t = thickness(x, z);
        return t == 0 ? Integer.MAX_VALUE : floor - t;
    }

    /** The deepest the underside can hang under the top block. */
    int deepest() {
        return deepest(depth);
    }

    /** {@link #deepest()} for an isle of this depth, before it is fitted. */
    static int deepest(int depth) {
        return RIM + (int) Math.ceil(depth * (1 + LOBES / 2));
    }

    /** How far the outline reaches from the centre along x and along z, at most. */
    int reachX() {
        return (int) Math.ceil(a * (1 + CAPES));
    }

    int reachZ() {
        return (int) Math.ceil(b * (1 + CAPES));
    }

    /** How far from the centre the ground ends going {@code dx}, {@code dz} (a unit step): the last column on the isle. */
    int rim(int dx, int dz) {
        int d = 0;
        while (on(cx + (d + 1) * dx, cz + (d + 1) * dz)) d++;
        return d;
    }

    /** Which band of the rock a block lies in, of {@code bands}: three blocks deep, warped a little across the isle. */
    int band(int x, int y, int z, int bands) {
        int warp = (int) Math.round(noise(x, z, 2 * LOBE, seed ^ 0x5DEECE66DL) * 4);
        return Math.floorMod(Math.floorDiv(y + warp, 3), bands);
    }

    /** Smooth value noise in 0..1 on a lattice of {@code cell} blocks. */
    static double noise(int x, int z, int cell, long seed) {
        int gx = Math.floorDiv(x, cell), gz = Math.floorDiv(z, cell);
        double fx = smooth(Math.floorMod(x, cell) / (double) cell), fz = smooth(Math.floorMod(z, cell) / (double) cell);
        double top = lerp(fx, corner(gx, gz, seed), corner(gx + 1, gz, seed));
        double low = lerp(fx, corner(gx, gz + 1, seed), corner(gx + 1, gz + 1, seed));
        return lerp(fz, top, low);
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double t, double from, double to) {
        return from + t * (to - from);
    }

    private static double corner(int gx, int gz, long seed) {
        long h = seed ^ gx * 0x9E3779B97F4A7C15L ^ gz * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }
}
