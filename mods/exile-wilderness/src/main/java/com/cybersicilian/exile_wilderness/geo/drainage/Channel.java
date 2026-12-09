package com.cybersicilian.exile_wilderness.geo.drainage;

import com.cybersicilian.exile_wilderness.geo.Seeded;

/**
 * The plan drawn at block scale. Each wet cell has a node near its centre (jittered from the seed); a stream runs from
 * the midpoint shared with each wet cell flowing into it to its node, and on to the midpoint shared with the cell it
 * flows to, each stretch a {@link Reach} fitted to the ground between (through the low ground, winding, its water
 * stepping down with the land). A headwater starts at its own node; a mouth runs on to the node of the sea cell it
 * reaches. The width grows with the catchment.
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
    private final TerrainLattice land;
    private final java.util.concurrent.ConcurrentHashMap<Integer, Reach[]> fitted = new java.util.concurrent.ConcurrentHashMap<>();
    /** Cells whose reaches are kept fitted: a few hundred kilobytes each thousand. */
    private static final int MAX_FITTED = 4096;
    /** How far above its cell's level a headwater's spring may stand where the ground is higher. */
    private static final int HEAD_RISE = 6;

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
        /**
         * Beside a stream, the highest its valley's side may stand here (the top block's y), from the nearest water
         * and how the reach bends there; {@link DrainagePlan#DRY} where no stream in the box lies within
         * {@link Reach#BANK}, so a box must reach that far past the columns that need it.
         */
        public final int[] bank;
        /** How far beyond the water's edge the bank here was set from, in whole blocks (0 where there is none). */
        public final byte[] off;
        /** For each stream column, the reach and sample whose centre is nearest it, and that distance squared. */
        private final Reach[] src;
        private final int[] sample;
        private final float[] near;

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
            bank = new int[w * h];
            off = new byte[w * h];
            src = new Reach[w * h];
            sample = new int[w * h];
            near = new float[w * h];
            java.util.Arrays.fill(level, DrainagePlan.DRY);
            java.util.Arrays.fill(bank, DrainagePlan.DRY);
            java.util.Arrays.fill(flow, (byte) -1);
            java.util.Arrays.fill(owner, -1);
            java.util.Arrays.fill(lake, DrainagePlan.DRY);
        }

        /** Keeps reach r's sample i as stream column k's nearest, if it is nearer than the one kept. */
        void nearest(int k, Reach r, int i, float d2) {
            if (src[k] == null || d2 < near[k]) {
                src[k] = r;
                sample[k] = i;
                near[k] = d2;
            }
        }

        /**
         * Shapes the valley's sides once every reach is stamped: each stream column's nearest sample is handed out
         * across the box (two raster passes, each column taking whichever of its neighbours' samples lies nearest it),
         * and every dry column within {@link Reach#BANK} of the water takes its bank from that sample. A valley side
         * wanders in steepness from place to place (0.85 to 1.45 a block on a straight run), so it reads as earth
         * rather than stairs.
         */
        void shapeBanks() {
            int n = w * h;
            boolean any = false;
            for (int k = 0; k < n && !any; k++) {
                any = src[k] != null;
            }
            if (!any) {
                return;
            }
            Reach[] r = src.clone();
            int[] s = sample.clone();
            double[] e = new double[n];
            for (int k = 0; k < n; k++) {
                e[k] = r[k] != null ? -1 : Double.MAX_VALUE;
            }
            int[] fx = {-1, -1, 0, 1};
            int[] fz = {0, -1, -1, -1};
            for (int pass = 0; pass < 2; pass++) {
                int sign = pass == 0 ? 1 : -1;
                for (int q = 0; q < n; q++) {
                    int k = pass == 0 ? q : n - 1 - q;
                    if (e[k] < 0) {
                        continue; // a stream column keeps its own
                    }
                    int x = k % w;
                    int z = k / w;
                    for (int d = 0; d < 4; d++) {
                        int nx = x + sign * fx[d];
                        int nz = z + sign * fz[d];
                        if (nx < 0 || nz < 0 || nx >= w || nz >= h) {
                            continue;
                        }
                        int nk = nz * w + nx;
                        if (r[nk] == null || r[nk] == r[k] && s[nk] == s[k]) {
                            continue;
                        }
                        double b = r[nk].beyond(s[nk], x0 + x + 0.5, z0 + z + 0.5);
                        if (b < e[k]) {
                            e[k] = b;
                            r[k] = r[nk];
                            s[k] = s[nk];
                        }
                    }
                }
            }
            for (int k = 0; k < n; k++) {
                if (level[k] != DrainagePlan.DRY || r[k] == null || e[k] > Reach.BANK) {
                    continue;
                }
                double px = x0 + k % w + 0.5;
                double pz = z0 + k / w + 0.5;
                double lean = 0.85 + 0.6 * Seeded.noise(0xBA4C, px / 7.0, pz / 7.0, 0x51);
                bank[k] = r[k].bank(s[k], px, pz, Math.max(0, e[k]), lean);
                off[k] = (byte) Math.ceil(Math.max(0, e[k]));
            }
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

    /** A channel over the plan's own reading of the land: each cell's ground level across it (for tests and tools). */
    public Channel(DrainagePlan plan, long seed) {
        this(plan, seed, null);
    }

    /** A channel whose reaches are fitted to the ground as it reads, or to the plan's cells when that's null. */
    public Channel(DrainagePlan plan, long seed, Ground ground) {
        this.plan = plan;
        this.grid = plan.grid();
        this.config = plan.config();
        this.seed = seed;
        this.land = new TerrainLattice(ground != null ? ground : (x, z, guess) -> {
            int c = cellAt(x, z);
            return c < 0 ? grid.seaLevel() - 20 : grid.surface()[c];
        });
    }

    public DrainagePlan plan() {
        return plan;
    }

    /** The ground at the lattice node at or west-north of (x, z), {@link TerrainLattice#STEP} blocks apart. */
    public int groundNode(int x, int z) {
        return land.node(Math.floorDiv(x, TerrainLattice.STEP), Math.floorDiv(z, TerrainLattice.STEP));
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
        // The farthest, along either axis, a cell's reaches stray from its centre.
        double reach = grid.cell() * (1 + config.jitter()) + Reach.MAX_MARGIN + Reach.MEANDER
                + config.maxHalf() * Reach.WIDEST + 2;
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
                    for (Reach r : reaches(c)) {
                        r.stamp(out);
                    }
                }
            }
        }
        if (lakes) {
            paintLakes(out);
        }
        out.shapeBanks();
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


    /** A wet cell's reaches, fitted on first use and kept a while: one from each wet cell flowing in, one out. */
    Reach[] reaches(int c) {
        Reach[] r = fitted.get(c);
        if (r != null) {
            return r;
        }
        r = fit(c);
        if (fitted.size() >= MAX_FITTED) {
            thin();
        }
        Reach[] had = fitted.putIfAbsent(c, r);
        return had != null ? had : r;
    }

    /**
     * Fits a cell's reaches. Each wet cell flowing in runs from the midpoint it shares with this one to this cell's
     * node, and this cell runs on from its node to the midpoint it shares with the next (a mouth to the sea cell's
     * node). Where reaches meet, the water stands as high as the ground there, kept between the plan's levels for the
     * cells either side, so it never rises downstream and both reaches that share a point agree on its level.
     */
    private Reach[] fit(int c) {
        int p = plan.parent(c);
        boolean mouth = p < 0 || plan.sea(p);
        double[] here = node(c);
        double[] end = p < 0 ? here : mouth ? node(p) : mid(here, node(p));
        int endLevel = mouth ? grid.seaLevel() - 1 : junction(end, plan.level(p), plan.level(c));
        double halfHere = config.halfWidth(plan.catchment(c));
        int i = grid.col(c);
        int j = grid.row(c);
        int[] from = new int[DI.length];
        int[] tops = new int[DI.length];
        int fed = 0;
        int top = Integer.MAX_VALUE;
        for (int d = 0; d < DI.length; d++) {
            int ui = i + DI[d];
            int uj = j + DJ[d];
            if (!grid.inside(ui, uj)) {
                continue;
            }
            int u = grid.index(ui, uj);
            if (plan.parent(u) == c && plan.wet(u)) {
                tops[d] = junction(mid(node(u), here), plan.level(c), plan.level(u));
                top = Math.min(top, tops[d]);
                from[fed++] = d;
            }
        }
        int nodeLevel = junction(here, plan.level(c), fed > 0 ? top : plan.level(c) + HEAD_RISE);
        Reach[] out = new Reach[fed + 1];
        for (int k = 0; k < fed; k++) {
            int d = from[k];
            int u = grid.index(i + DI[d], j + DJ[d]);
            out[k] = Reach.fit(mid(node(u), here), here, tops[d], nodeLevel, config.halfWidth(plan.catchment(u)), halfHere,
                    wind(), Seeded.hash(seed, i, j, 0xB0 + d), u, land);
        }
        out[fed] = Reach.fit(here, end, nodeLevel, endLevel, halfHere, halfHere, wind(), Seeded.hash(seed, i, j, 0xBF), c, land);
        return out;
    }

    /** How much reaches wind: the config's bow against its default. */
    private double wind() {
        return config.bow() / DrainageConfig.DEFAULT.bow();
    }

    /** The water top where reaches meet at a point: the ground's there, kept between lo and hi. */
    private int junction(double[] at, int lo, int hi) {
        return Math.max(lo, Math.min(hi, (int) Math.round(land.height(at[0], at[1]))));
    }

    /** Drops every other fitted cell; the next paint that needs one fits it again. */
    private void thin() {
        boolean drop = false;
        for (java.util.Iterator<Integer> it = fitted.keySet().iterator(); it.hasNext(); ) {
            it.next();
            if (drop) {
                it.remove();
            }
            drop = !drop;
        }
    }

    private static double[] mid(double[] a, double[] b) {
        return new double[] {(a[0] + b[0]) / 2, (a[1] + b[1]) / 2};
    }
}
