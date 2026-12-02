package com.cybersicilian.exile_wilderness.world.landmark;

/**
 * Finds a mountain's summit on the land's broad shape (a smooth ground field, the lifted offset: no crags), and says
 * which chunk owns it. Every chunk may ask; only the chunk the summit stands in answers, so one summit gets exactly
 * one landmark however many chunks look at it, with no placement grid to line up. A summit is the top of a climb
 * from the chunk's middle, and it counts only when nothing within its prominence radius stands higher, so a bump on
 * a ridge is not a peak. Pure: the field is all it reads.
 */
public final class SummitSearch {
    /** The land's broad height at a column. */
    public interface Field {
        double at(int x, int z);
    }

    /** A summit's column and its broad height. */
    public record Summit(int x, int z, double height) {
    }

    /** How far the broad ground may climb from a chunk's middle to a summit inside that chunk. */
    static final double SLACK = 64;
    /** The rings a prominence check reads, this far apart, sixteen bearings each. */
    static final int RING = 24;
    private static final int BEARINGS = 16;

    private SummitSearch() {
    }

    /**
     * The summit owned by the 16x16 chunk whose corner is (x0, z0): broad ground at least minHeight, and nothing
     * within prominence blocks higher. Null when the chunk holds none.
     */
    public static Summit in(int x0, int z0, Field ground, double minHeight, int prominence) {
        int mx = x0 + 8;
        int mz = z0 + 8;
        if (!(ground.at(mx, mz) + SLACK >= minHeight)) {
            return null; // low ground, or no field yet (NaN)
        }
        Summit top = climb(mx, mz, ground);
        if (top.x < x0 || top.x > x0 + 15 || top.z < z0 || top.z > z0 + 15 || top.height < minHeight) {
            return null;
        }
        return prominent(top, ground, prominence) ? top : null;
    }

    /** Walks uphill from (x, z) in shrinking steps to a local top of the field. */
    public static Summit climb(int x, int z, Field ground) {
        double h = ground.at(x, z);
        for (int step = 16; step >= 1; step /= 2) {
            boolean moved = true;
            for (int guard = 0; moved && guard < 64; guard++) {
                moved = false;
                int bx = x;
                int bz = z;
                double bh = h;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if ((dx | dz) == 0) {
                            continue;
                        }
                        double nh = ground.at(x + dx * step, z + dz * step);
                        if (nh > bh) {
                            bx = x + dx * step;
                            bz = z + dz * step;
                            bh = nh;
                        }
                    }
                }
                if (bh > h) {
                    x = bx;
                    z = bz;
                    h = bh;
                    moved = true;
                }
            }
        }
        return new Summit(x, z, h);
    }

    /** Whether nothing on the rings out to radius stands higher than the summit. */
    static boolean prominent(Summit s, Field ground, int radius) {
        for (int r = RING; r <= radius; r += RING) {
            for (int b = 0; b < BEARINGS; b++) {
                double a = b * (2 * Math.PI / BEARINGS);
                int x = s.x + (int) Math.round(Math.cos(a) * r);
                int z = s.z + (int) Math.round(Math.sin(a) * r);
                if (ground.at(x, z) > s.height) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * How broad a summit is: the share of columns within radius whose top stands no more than drop below the summit's
     * top (the Gale Orrery's test for a peak that can hold it). Reads three rings of eight bearings.
     */
    public static double breadth(int x, int z, int top, int radius, int drop, Heights heights) {
        int near = 0;
        int all = 0;
        for (int ring = 1; ring <= 3; ring++) {
            int r = radius * ring / 3;
            for (int b = 0; b < 8; b++) {
                double a = (b + ring * 0.5) * (Math.PI / 4);
                int h = heights.top(x + (int) Math.round(Math.cos(a) * r), z + (int) Math.round(Math.sin(a) * r));
                all++;
                if (h >= top - drop) {
                    near++;
                }
            }
        }
        return (double) near / all;
    }

    /** The real ground's top block at a column (crags and all), from the generator. */
    public interface Heights {
        int top(int x, int z);
    }

    /** A real top block: its column and its y. */
    public record Top(int x, int z, int y) {
    }

    /** The highest real top within reach of (x, z): a coarse pass every 4 blocks, then every block round the best. */
    public static Top highest(int x, int z, int reach, Heights heights) {
        int bx = x;
        int bz = z;
        int bh = heights.top(x, z);
        for (int dx = -reach; dx <= reach; dx += 4) {
            for (int dz = -reach; dz <= reach; dz += 4) {
                int h = heights.top(x + dx, z + dz);
                if (h > bh) {
                    bx = x + dx;
                    bz = z + dz;
                    bh = h;
                }
            }
        }
        int cx = bx;
        int cz = bz;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int h = heights.top(cx + dx, cz + dz);
                if (h > bh) {
                    bx = cx + dx;
                    bz = cz + dz;
                    bh = h;
                }
            }
        }
        return new Top(bx, bz, bh);
    }
}
