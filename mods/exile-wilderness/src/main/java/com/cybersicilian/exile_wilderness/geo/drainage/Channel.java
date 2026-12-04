package com.cybersicilian.exile_wilderness.geo.drainage;

import com.cybersicilian.exile_wilderness.geo.Seeded;

/**
 * The plan drawn at block scale. Each wet cell has a node near its centre (jittered from the seed); a stream runs from
 * the midpoint shared with each wet cell flowing into it to the midpoint shared with the cell it flows to, bent
 * through its own node (a quadratic Bezier, so reaches join smoothly at the midpoints) and bowed a little off the
 * chord. A headwater starts at its own node; a mouth runs on to the node of the sea cell it reaches. The water top
 * falls from the cell's level to the next cell's along the way, and the width grows with the catchment.
 *
 * <p>Every column's answer depends only on the plan and the seed, never on which chunk asks first, so neighbouring
 * chunks carve the same stream across their shared edge. Pure: no Minecraft types.
 */
public final class Channel {
    private static final int[] DI = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DJ = {0, 0, 1, -1, 1, -1, 1, -1};

    private final DrainagePlan plan;
    private final DrainageGrid grid;
    private final DrainageConfig config;
    private final long seed;

    /**
     * What the plan asks of each column of a box: its water top, depth and heading if a stream runs there, its lake's
     * top.
     */
    public static final class Columns {
        public final int x0;
        public final int z0;
        public final int w;
        public final int h;
        public final int[] level;
        public final byte[] depth;
        public final int[] lake;
        /** Which way the stream runs here, one of {@link #HEADINGS} (0 east, counting toward south), or -1. */
        public final byte[] flow;
        /** The plan cell whose water runs here (a reach's first half is its upstream cell's), or -1. */
        public final int[] owner;

        public Columns(int x0, int z0, int w, int h) {
            this.x0 = x0;
            this.z0 = z0;
            this.w = w;
            this.h = h;
            level = new int[w * h];
            depth = new byte[w * h];
            lake = new int[w * h];
            flow = new byte[w * h];
            owner = new int[w * h];
            java.util.Arrays.fill(level, DrainagePlan.DRY);
            java.util.Arrays.fill(flow, (byte) -1);
            java.util.Arrays.fill(owner, -1);
            java.util.Arrays.fill(lake, DrainagePlan.DRY);
        }

        public int index(int x, int z) {
            int dx = x - x0;
            int dz = z - z0;
            return dx < 0 || dz < 0 || dx >= w || dz >= h ? -1 : dz * w + dx;
        }

        public boolean any() {
            for (int k = 0; k < level.length; k++) {
                if (level[k] != DrainagePlan.DRY || lake[k] != DrainagePlan.DRY) {
                    return true;
                }
            }
            return false;
        }
    }

    /** How many headings a stream's direction is rounded to. */
    public static final int HEADINGS = 16;

    /** The heading nearest a direction {x, z} (any length): 0 east (+x), counting toward south (+z). */
    public static byte heading(double x, double z) {
        return (byte) Math.floorMod(Math.round(Math.atan2(z, x) / (2 * Math.PI / HEADINGS)), HEADINGS);
    }

    public Channel(DrainagePlan plan, long seed) {
        this.plan = plan;
        this.grid = plan.grid();
        this.config = plan.config();
        this.seed = seed;
    }

    public DrainagePlan plan() {
        return plan;
    }

    /** The cell holding a column, or -1 off the grid. */
    public int cellAt(int x, int z) {
        int i = grid.cellOf(x);
        int j = grid.cellOf(z);
        return grid.inside(i, j) ? grid.index(i, j) : -1;
    }

    /** A cell's node: its centre, wandered by the jitter. */
    public double[] node(int cell) {
        int i = grid.col(cell);
        int j = grid.row(cell);
        double spread = config.jitter() * grid.cell();
        return new double[] {
                grid.centre(i) + (Seeded.unit(Seeded.hash(seed, i, j, 0xD1)) * 2 - 1) * spread,
                grid.centre(j) + (Seeded.unit(Seeded.hash(seed, i, j, 0xD2)) * 2 - 1) * spread};
    }

    /** Which way a wet cell's water runs, as a unit {x, z}; {0, 0} for a lake or dry ground. */
    public double[] flow(int cell) {
        if (cell < 0 || !plan.wet(cell) || plan.lake(cell) != DrainagePlan.DRY && plan.level(cell) >= plan.lake(cell)) {
            return new double[2];
        }
        return toward(cell, plan.parent(cell));
    }

    /** The unit direction from a cell's node to its parent's, {0, 0} at sea. */
    public double[] toward(int cell, int parent) {
        if (parent < 0) {
            return new double[2];
        }
        double[] a = node(cell);
        double[] b = node(parent);
        double dx = b[0] - a[0];
        double dz = b[1] - a[1];
        double len = Math.sqrt(dx * dx + dz * dz);
        return len < 1e-9 ? new double[2] : new double[] {dx / len, dz / len};
    }

    /** Which way the land drains at a column: the four nearest cells' ways to their parents, blended; {0, 0} for none. */
    public double[] drift(int x, int z) {
        double gx = (x + 0.5 - grid.origin()) / grid.cell() - 0.5;
        double gz = (z + 0.5 - grid.origin()) / grid.cell() - 0.5;
        int i0 = (int) Math.floor(gx);
        int j0 = (int) Math.floor(gz);
        double[] sum = new double[2];
        for (int j = j0; j <= j0 + 1; j++) {
            for (int i = i0; i <= i0 + 1; i++) {
                if (!grid.inside(i, j)) {
                    continue;
                }
                int cell = grid.index(i, j);
                double[] way = toward(cell, plan.parent(cell));
                double share = (1 - Math.abs(gx - i)) * (1 - Math.abs(gz - j));
                sum[0] += way[0] * share;
                sum[1] += way[1] * share;
            }
        }
        return sum;
    }

    /** Fills a box's columns with the plan's streams and lakes. */
    public Columns paint(int x0, int z0, int w, int h) {
        Columns out = new Columns(x0, z0, w, h);
        double reach = grid.cell() * (1.5 + config.jitter() + config.bow()) + config.maxHalf() + 2;
        int i0 = grid.cellOf((int) Math.floor(x0 - reach));
        int i1 = grid.cellOf((int) Math.ceil(x0 + w + reach));
        int j0 = grid.cellOf((int) Math.floor(z0 - reach));
        int j1 = grid.cellOf((int) Math.ceil(z0 + h + reach));
        boolean lakes = false;
        for (int j = Math.max(0, j0); j <= Math.min(grid.size() - 1, j1); j++) {
            for (int i = Math.max(0, i0); i <= Math.min(grid.size() - 1, i1); i++) {
                int c = grid.index(i, j);
                lakes |= plan.lake(c) != DrainagePlan.DRY;
                if (plan.wet(c)) {
                    paintReaches(c, out);
                }
            }
        }
        if (lakes) {
            paintLakes(out);
        }
        return out;
    }

    /** How far a lake's shore wanders off its cells' squares, in cells (each way). */
    private static final double SHORE_WANDER = 0.3;
    /** The share of lake a column's blended field needs to be under the lake: under one half reaches past the cells. */
    private static final double SHORE_LEVEL = 0.35;

    /**
     * Lakes, drawn with a shore of their own rather than their cells' squares (Ian, 2026-12-04: "your bodies of water
     * have straight edges"). Each lake cell counts 1 at its centre and dry cells 0; a column blends its four nearest
     * cells (eased) at a point the seed has wandered up to {@link #SHORE_WANDER} of a cell, and is the lake's when the
     * blend reaches {@link #SHORE_LEVEL}. Corners round off, edges meander, and the footprint reaches a little past
     * the cells, so most of a shore is where the ground rises over the water, not where the plan's grid ends.
     */
    private void paintLakes(Columns out) {
        for (int z = out.z0; z < out.z0 + out.h; z++) {
            for (int x = out.x0; x < out.x0 + out.w; x++) {
                int top = lakeAt(x, z);
                if (top != DrainagePlan.DRY) {
                    int k = out.index(x, z);
                    out.lake[k] = Math.min(out.lake[k], top);
                }
            }
        }
    }

    /** The lake top over a column, or {@link DrainagePlan#DRY}: the shore field of {@link #paintLakes}. */
    public int lakeAt(int x, int z) {
        double gx = (x + 0.5 - grid.origin()) / grid.cell() - 0.5 + SHORE_WANDER * wander(x, z, 0x5A1);
        double gz = (z + 0.5 - grid.origin()) / grid.cell() - 0.5 + SHORE_WANDER * wander(x, z, 0x5A2);
        int i0 = (int) Math.floor(gx);
        int j0 = (int) Math.floor(gz);
        double tx = ease(gx - i0);
        double tz = ease(gz - j0);
        double share = 0;
        int top = DrainagePlan.DRY;
        for (int j = j0; j <= j0 + 1; j++) {
            for (int i = i0; i <= i0 + 1; i++) {
                if (!grid.inside(i, j)) {
                    continue;
                }
                int lake = plan.lake(grid.index(i, j));
                double weight = (i == i0 ? 1 - tx : tx) * (j == j0 ? 1 - tz : tz);
                if (lake == DrainagePlan.DRY || weight <= 0) {
                    continue;
                }
                share += weight;
                top = Math.min(top, lake);
            }
        }
        return share >= SHORE_LEVEL ? top : DrainagePlan.DRY;
    }

    /** Two octaves of the seed's value noise, in [-1, 1]: a broad sway with a finer ripple on it. */
    private double wander(int x, int z, int salt) {
        double broad = Seeded.noise(seed, x / 23.0, z / 23.0, salt);
        double fine = Seeded.noise(seed, x / 8.0, z / 8.0, salt + 1);
        return (broad * 0.7 + fine * 0.3) * 2 - 1;
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    private void paintReaches(int c, Columns out) {
        int p = plan.parent(c);
        boolean mouth = p < 0 || plan.sea(p);
        double[] here = node(c);
        double[] next = p < 0 ? here : node(p);
        double[] end = mouth ? next : mid(here, next);
        int fromLevel = plan.level(c);
        int toLevel = mouth ? grid.seaLevel() - 1 : plan.level(p);
        double halfHere = config.halfWidth(plan.catchment(c));
        int i = grid.col(c);
        int j = grid.row(c);
        boolean fed = false;
        for (int d = 0; d < DI.length; d++) {
            int ui = i + DI[d];
            int uj = j + DJ[d];
            if (!grid.inside(ui, uj)) {
                continue;
            }
            int u = grid.index(ui, uj);
            if (plan.parent(u) == c && plan.wet(u)) {
                fed = true;
                double half = config.halfWidth(plan.catchment(u));
                reach(mid(node(u), here), here, end, fromLevel, toLevel, half, halfHere, Seeded.hash(seed, i, j, 0xB0 + d),
                        u, c, out);
            }
        }
        if (!fed) {
            reach(here, here, end, fromLevel, toLevel, halfHere, halfHere, Seeded.hash(seed, i, j, 0xBF), c, c, out);
        }
    }

    private static double[] mid(double[] a, double[] b) {
        return new double[] {(a[0] + b[0]) / 2, (a[1] + b[1]) / 2};
    }

    /**
     * One reach: a Bezier from a through control c to b, sampled every half block onto the columns it covers. Its first
     * half is the water of ownerIn (the cell flowing in), the rest of ownerOut (the cell it runs through).
     */
    private void reach(double[] a, double[] c, double[] b, int fromLevel, int toLevel, double fromHalf, double toHalf,
                       long hash, int ownerIn, int ownerOut, Columns out) {
        double len = Math.hypot(c[0] - a[0], c[1] - a[1]) + Math.hypot(b[0] - c[0], b[1] - c[1]);
        int steps = Math.max(2, (int) Math.ceil(len / 0.5));
        double bow = (Seeded.unit(hash) * 2 - 1) * config.bow() * grid.cell();
        int drop = fromLevel - toLevel;
        for (int s = 0; s <= steps; s++) {
            double t = (double) s / steps;
            double u = 1 - t;
            double px = u * u * a[0] + 2 * u * t * c[0] + t * t * b[0];
            double pz = u * u * a[1] + 2 * u * t * c[1] + t * t * b[1];
            double tx = 2 * u * (c[0] - a[0]) + 2 * t * (b[0] - c[0]);
            double tz = 2 * u * (c[1] - a[1]) + 2 * t * (b[1] - c[1]);
            double tl = Math.hypot(tx, tz);
            byte heading = -1;
            if (tl > 1e-9) {
                double off = bow * Math.sin(Math.PI * t);
                px += -tz / tl * off;
                pz += tx / tl * off;
                heading = heading(tx, tz);
            }
            int lvl = fromLevel - (int) Math.floor(drop * t);
            double half = fromHalf + (toHalf - fromHalf) * t;
            stamp(px, pz, half, lvl, (byte) DrainageConfig.depth(half), heading, t < 0.5 ? ownerIn : ownerOut, out);
        }
    }

    /** Marks the columns within half of a point; where reaches overlap, the lower water (further down) sets the heading. */
    private static void stamp(double px, double pz, double half, int lvl, byte depth, byte heading, int owner,
                              Columns out) {
        double r2 = Math.max(half * half, 0.3);
        int r = (int) Math.ceil(Math.max(half, 0.6));
        int cx = (int) Math.floor(px);
        int cz = (int) Math.floor(pz);
        if (cx + r < out.x0 || cz + r < out.z0 || cx - r >= out.x0 + out.w || cz - r >= out.z0 + out.h) {
            return; // nowhere near the box
        }
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                double ex = cx + dx + 0.5 - px;
                double ez = cz + dz + 0.5 - pz;
                if (ex * ex + ez * ez > r2) {
                    continue;
                }
                int k = out.index(cx + dx, cz + dz);
                if (k < 0) {
                    continue;
                }
                if (lvl <= out.level[k]) {
                    out.level[k] = lvl;
                    if (heading >= 0) {
                        out.flow[k] = heading;
                    }
                    out.owner[k] = owner;
                }
                if (depth > out.depth[k]) {
                    out.depth[k] = depth;
                }
            }
        }
    }
}
