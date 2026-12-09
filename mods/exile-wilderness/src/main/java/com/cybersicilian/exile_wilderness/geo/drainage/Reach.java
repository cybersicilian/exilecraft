package com.cybersicilian.exile_wilderness.geo.drainage;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;

/**
 * One stretch of stream between two fixed points where reaches meet, fitted to the land the way water finds it
 * (docs/worldgen.md § Water). The path is the cheapest way through the low ground of a corridor around the straight
 * line, smoothed; it then winds from side to side, less where the reach is steep and never up the valley's side. The
 * water top follows the ground along the path, stepping down where the ground does and never rising, held between the
 * levels its two ends are given and ramped into the lower one; where the ground rises ahead the stream cuts through.
 * The width wanders a little along the way and narrows down steep runs, and a fall of two blocks or more digs a
 * plunge pool below it, wider than the stream where the fall is three or more.
 *
 * <p>Beside the water a reach shapes its valley: how high the ground may stand at each distance from the water's edge
 * ({@link Channel.Columns#bank}). On a straight run the land rises about a block a block; through a bend the outside is
 * a steeper cut bank and the inside a flat floodplain level with the water, wider the wider the stream, before it rises
 * gently (the cross-section of delvr's MIT-licensed Streams, whose reaches slope 2 a block on the outside of a meander
 * and lie flat for several blocks on the inside).
 *
 * <p>A reach depends only on its ends, their levels, widths and hash, and the land, so every chunk that asks gets the
 * same one. Pure: no Minecraft types.
 */
public final class Reach {
    /** The widest the path search strays from the straight line, in blocks. */
    public static final double MAX_MARGIN = 24;
    /** The most a reach winds to either side at the usual swing, in blocks. */
    private static final double SWING = 6;
    /** The most a reach's swing is scaled by; with {@link #SWING} it bounds how far a reach winds. */
    public static final double MAX_WIND = 1.5;
    /** The most a reach winds to either side, in blocks. */
    public static final double MEANDER = SWING * MAX_WIND;
    /** How much the width wanders about its trend, as a share. */
    private static final double WOBBLE = 0.25;
    /** The widest a reach's half-width gets, as a share of the wider end's. */
    public static final double WIDEST = 1 + WOBBLE;
    private static final double SAMPLE = 0.5;
    private static final double MIN_GRID = 2;
    private static final double MIN_MARGIN = 12;
    /** What each block of ground above the lower end's water adds to a block of path. */
    private static final double CLIMB = 0.25;
    /** What straying the whole margin from the straight line adds to a block of path. */
    private static final double STRAY = 2;
    /** Blocks of run per block of drop where a reach must ramp down into its lower end. */
    private static final double RAMP = 2;
    /** The farthest beyond the water's edge a reach shapes its valley's sides, in blocks. */
    public static final int BANK = 12;
    /** How much steeper a bend's outside bank is than a straight run's, at the sharpest bend. */
    private static final double CUT = 1.5;
    /** How wide a bend's inside floodplain lies, in blocks: this plus as much again per block of half-width. */
    private static final double PLAIN = 1;
    /** A fall at least this high digs its plunge pool wider than the stream. */
    private static final int TALL = 3;
    /** Where the lattice's ground falls faster than this, blocks a block, the profile reads the ground itself. */
    private static final double STEEP = 0.25;
    /** How far either side of a steep stretch the ground itself is read, in samples: to find its lip. */
    private static final int LIP = 8;

    final float[] x;
    final float[] z;
    final float[] half;
    final int[] level;
    final byte[] depth;
    final byte[] heading;
    /** The path's direction at each sample, a unit vector. */
    final float[] tx;
    final float[] tz;
    /** How sharply the path bends at each sample: 0 straight to 1 at the sharpest, signed as the turn (toward +z). */
    final float[] bend;
    final int owner;
    private final int minX;
    private final int minZ;
    private final int maxX;
    private final int maxZ;

    private Reach(double[] xs, double[] zs, double[] halves, int[] level, byte[] depth, double[][] tangent,
                  double[] bend, int owner) {
        int n = xs.length;
        this.x = new float[n];
        this.z = new float[n];
        this.half = new float[n];
        this.tx = new float[n];
        this.tz = new float[n];
        this.bend = new float[n];
        this.heading = new byte[n];
        int x0 = Integer.MAX_VALUE;
        int z0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE;
        int z1 = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            x[i] = (float) xs[i];
            z[i] = (float) zs[i];
            half[i] = (float) halves[i];
            tx[i] = (float) tangent[0][i];
            tz[i] = (float) tangent[1][i];
            this.bend[i] = (float) bend[i];
            heading[i] = tx[i] == 0 && tz[i] == 0 ? -1 : Channel.heading(tx[i], tz[i]);
            int r = (int) Math.ceil(Math.max(halves[i], 0.6)) + 1;
            x0 = Math.min(x0, (int) Math.floor(xs[i]) - r);
            z0 = Math.min(z0, (int) Math.floor(zs[i]) - r);
            x1 = Math.max(x1, (int) Math.floor(xs[i]) + r);
            z1 = Math.max(z1, (int) Math.floor(zs[i]) + r);
        }
        this.level = level;
        this.depth = depth;
        this.owner = owner;
        this.minX = x0;
        this.minZ = z0;
        this.maxX = x1;
        this.maxZ = z1;
    }

    /**
     * Fits a reach from a to b. Its water starts no higher than start and ends at end (start &ge; end); its half-width
     * runs from halfA to halfB about the wandering, it winds wind times the usual swing (0 straight, at most
     * {@link #MAX_WIND}), and its columns belong to owner.
     */
    public static Reach fit(double[] a, double[] b, int start, int end, double halfA, double halfB, double wind,
                            long hash, int owner, TerrainLattice land) {
        double[][] line = route(a, b, end, land);
        line = wind(line[0], line[1], start, end, (halfA + halfB) / 2, Math.max(0, Math.min(MAX_WIND, wind)), hash, land);
        double[] xs = line[0];
        double[] zs = line[1];
        int n = xs.length;
        double[] s = arc(xs, zs);
        double len = s[n - 1];
        int[] level = profile(xs, zs, s, start, end, land);
        double[] halves = new double[n];
        byte[] depth = new byte[n];
        for (int i = 0; i < n; i++) {
            double trend = len > 0 ? halfA + (halfB - halfA) * s[i] / len : halfB;
            double wobble = (Seeded.noise(hash, s[i] / 12, 0.5, 0x57) * 2 - 1) * WOBBLE * taper(s[i], len, 6);
            int back = Math.max(0, i - 16);
            int ahead = Math.min(n - 1, i + 16);
            double steep = (level[back] - level[ahead]) / Math.max(1, s[ahead] - s[back]);
            halves[i] = Math.max(0.9, trend * (1 + wobble) * clamp(1 - 1.5 * steep, 0.6, 1));
            depth[i] = (byte) DrainageConfig.depth(halves[i]);
        }
        for (int i = 1; i < n; i++) { // a plunge pool where a fall lands, rounder than the stream under a tall one
            int drop = level[i - 1] - level[i];
            if (drop < 2) {
                continue;
            }
            double wide = halves[i];
            int span = Math.max(6, (int) Math.ceil((2 + 2.5 * wide) / SAMPLE));
            for (int k = i; k < Math.min(n, i + span); k++) {
                if (drop >= TALL) {
                    halves[k] = Math.max(halves[k], wide * (1 + 0.5 * Math.sin(Math.PI * (k - i + 1) / (span + 1))));
                }
                depth[k] = (byte) Math.max(depth[k], DrainageConfig.depth(halves[k]) + Math.min(3, drop));
            }
        }
        double[][] tangent = tangents(xs, zs);
        return new Reach(xs, zs, halves, level, depth, tangent, bends(tangent, s, halves), owner);
    }

    /** The path's unit direction at each sample, {0, 0} where it has no length. */
    private static double[][] tangents(double[] xs, double[] zs) {
        int n = xs.length;
        double[][] t = new double[2][n];
        for (int i = 0; i < n; i++) {
            int p = Math.max(0, i - 1);
            int q = Math.min(n - 1, i + 1);
            double dx = xs[q] - xs[p];
            double dz = zs[q] - zs[p];
            double l = Math.hypot(dx, dz);
            if (l > 1e-9) {
                t[0][i] = dx / l;
                t[1][i] = dz / l;
            }
        }
        return t;
    }

    /**
     * How sharply the path bends at each sample against its width, smoothed: 0 where it runs straight or turns no
     * tighter than twenty-five half-widths, 1 where it turns as tight as five; signed as the turn (toward +z).
     */
    private static double[] bends(double[][] t, double[] s, double[] halves) {
        int n = s.length;
        double[] angle = new double[n];
        for (int i = 0; i < n; i++) {
            angle[i] = Math.atan2(t[1][i], t[0][i]);
            if (i > 0) { // unwrapped, so a turn through west reads as a turn
                angle[i] += 2 * Math.PI * Math.round((angle[i - 1] - angle[i]) / (2 * Math.PI));
            }
        }
        double[] bend = new double[n];
        for (int i = 0; i < n; i++) {
            int p = Math.max(0, i - 4);
            int q = Math.min(n - 1, i + 4);
            double curve = (angle[q] - angle[p]) / Math.max(1e-9, s[q] - s[p]);
            double tight = (Math.abs(curve) * Math.max(1, halves[i]) - 0.04) / 0.16;
            bend[i] = Math.signum(curve) * clamp(tight, 0, 1);
        }
        smooth(bend, 6);
        return bend;
    }

    /** Marks the columns of a box this reach covers; where water overlaps, the lower sets the heading and owner. */
    void stamp(Channel.Columns out) {
        if (maxX < out.x0 || maxZ < out.z0 || minX >= out.x0 + out.w || minZ >= out.z0 + out.h) {
            return;
        }
        for (int i = 0; i < x.length; i++) {
            stampAt(i, out);
        }
    }

    /**
     * One sample's disc: the bed U-shaped, deepest in the middle and one block at the edge. Each column keeps the
     * sample whose centre is nearest it, from which its banks are shaped ({@link Channel.Columns#shapeBanks}).
     */
    private void stampAt(int i, Channel.Columns out) {
        double hw = half[i];
        double r2 = Math.max(hw * hw, 0.3);
        int r = (int) Math.ceil(Math.max(hw, 0.6));
        int cx = (int) Math.floor(x[i]);
        int cz = (int) Math.floor(z[i]);
        int lx = Math.max(-r, out.x0 - cx);
        int hx = Math.min(r, out.x0 + out.w - 1 - cx);
        int lz = Math.max(-r, out.z0 - cz);
        int hz = Math.min(r, out.z0 + out.h - 1 - cz);
        for (int dz = lz; dz <= hz; dz++) {
            for (int dx = lx; dx <= hx; dx++) {
                double ex = cx + dx + 0.5 - x[i];
                double ez = cz + dz + 0.5 - z[i];
                double e2 = ex * ex + ez * ez;
                if (e2 > r2) {
                    continue;
                }
                int k = out.index(cx + dx, cz + dz);
                out.nearest(k, this, i, (float) e2);
                if (level[i] <= out.level[k]) {
                    out.level[k] = level[i];
                    if (heading[i] >= 0) {
                        out.flow[k] = heading[i];
                    }
                    out.owner[k] = owner;
                }
                int dep = 1 + (int) Math.round((depth[i] - 1) * (1 - e2 / r2));
                if (dep > out.depth[k]) {
                    out.depth[k] = (byte) dep;
                }
            }
        }
    }

    /**
     * How high over the water the valley's side may stand e blocks beyond the water's edge, at offset {ex, ez} from
     * sample i: the column's lean ({@link Channel.Columns#lean}) a block where the reach runs straight; through a bend,
     * steeper on the outside and, on the inside, level with the water across the floodplain before rising gently.
     */
    /**
     * How far a point lies beyond sample i's water's edge, in blocks (negative inside it).
     */
    double beyond(int i, double px, double pz) {
        double dx = px - x[i];
        double dz = pz - z[i];
        return Math.sqrt(dx * dx + dz * dz) - half[i];
    }

    /** The highest the valley's side may stand at a point e blocks beyond sample i's water, with that lean. */
    int bank(int i, double px, double pz, double e, double lean) {
        return level[i] + rise(i, px - x[i], pz - z[i], e, lean);
    }

    private int rise(int i, double ex, double ez, double e, double lean) {
        // How squarely the column lies to the bend's inside (1), outside (-1), or ahead or behind the sample (0): a
        // column off the end of a sample is the next sample's to shape.
        double b = bend[i] * (tx[i] * ez - tz[i] * ex) / Math.max(1e-9, Math.sqrt(ex * ex + ez * ez));
        if (b > 0) { // the inside of the bend: the turn is toward this side
            double plain = b * PLAIN * (1 + Math.max(1, half[i]));
            return (int) Math.round(Math.max(0, e - plain) * lean * (1 - 0.3 * b));
        }
        return Math.max(1, (int) Math.round(e * lean * (1 - CUT * b)));
    }

    /** The cheapest way from a to b through the low ground of a corridor around the line, smoothed and resampled. */
    private static double[][] route(double[] a, double[] b, int end, TerrainLattice land) {
        double chord = Math.hypot(b[0] - a[0], b[1] - a[1]);
        double grid = Math.max(MIN_GRID, chord / 40);
        if (chord < 2 * grid) {
            return resample(new double[] {a[0], b[0]}, new double[] {a[1], b[1]});
        }
        double margin = Math.min(MAX_MARGIN, Math.max(MIN_MARGIN, 0.3 * chord));
        double ox = Math.min(a[0], b[0]) - margin;
        double oz = Math.min(a[1], b[1]) - margin;
        int nx = (int) Math.ceil((Math.abs(b[0] - a[0]) + 2 * margin) / grid) + 1;
        int nz = (int) Math.ceil((Math.abs(b[1] - a[1]) + 2 * margin) / grid) + 1;
        double[] cost = new double[nx * nz];
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                double px = ox + i * grid;
                double pz = oz + j * grid;
                double stray = toSegment(px, pz, a, b) / margin;
                cost[j * nx + i] = 1 + CLIMB * Math.max(0, land.height(px, pz) - (end + 1)) + STRAY * stray * stray;
            }
        }
        int from = (int) Math.round((a[1] - oz) / grid) * nx + (int) Math.round((a[0] - ox) / grid);
        int to = (int) Math.round((b[1] - oz) / grid) * nx + (int) Math.round((b[0] - ox) / grid);
        int[] prev = cheapest(cost, nx, nz, grid, from, to);
        int count = 0;
        int[] path = new int[nx * nz];
        for (int k = to; k >= 0 && count < path.length; k = k == from ? -1 : prev[k]) {
            path[count++] = k;
        }
        double[] px = new double[count + 2];
        double[] pz = new double[count + 2];
        int m = 0;
        px[m] = a[0];
        pz[m++] = a[1];
        for (int c = count - 1; c >= 0; c--) {
            double gx = ox + (path[c] % nx) * grid;
            double gz = oz + (path[c] / nx) * grid;
            if (Math.hypot(gx - a[0], gz - a[1]) > grid && Math.hypot(gx - b[0], gz - b[1]) > grid) {
                px[m] = gx;
                pz[m++] = gz;
            }
        }
        px[m] = b[0];
        pz[m++] = b[1];
        double[][] line = {Arrays.copyOf(px, m), Arrays.copyOf(pz, m)};
        for (int pass = 0; pass < 3; pass++) {
            line = chaikin(line[0], line[1]);
        }
        return resample(line[0], line[1]);
    }

    /** Dijkstra over the corridor's points, 8 neighbours; each step costs its length times its ends' mean cost. */
    private static int[] cheapest(double[] cost, int nx, int nz, double grid, int from, int to) {
        double[] dist = new double[cost.length];
        int[] prev = new int[cost.length];
        Arrays.fill(dist, Double.MAX_VALUE);
        Arrays.fill(prev, -1);
        PriorityQueue<double[]> queue = new PriorityQueue<>(Comparator.comparingDouble((double[] e) -> e[0]));
        dist[from] = 0;
        queue.add(new double[] {0, from});
        while (!queue.isEmpty()) {
            double[] e = queue.poll();
            int p = (int) e[1];
            if (e[0] > dist[p]) {
                continue;
            }
            if (p == to) {
                break;
            }
            int pi = p % nx;
            int pj = p / nx;
            for (int dj = -1; dj <= 1; dj++) {
                for (int di = -1; di <= 1; di++) {
                    int qi = pi + di;
                    int qj = pj + dj;
                    if ((di | dj) == 0 || qi < 0 || qj < 0 || qi >= nx || qj >= nz) {
                        continue;
                    }
                    int q = qj * nx + qi;
                    double step = (di != 0 && dj != 0 ? Math.sqrt(2) : 1) * grid;
                    double d = e[0] + step * (cost[p] + cost[q]) / 2;
                    if (d < dist[q]) {
                        dist[q] = d;
                        prev[q] = p;
                        queue.add(new double[] {d, q});
                    }
                }
            }
        }
        return prev;
    }

    /** Winds a path from side to side: less where it's steep, eased in at both ends, never far up the valley's side. */
    private static double[][] wind(double[] xs, double[] zs, int start, int end, double half, double swing, long hash,
                                   TerrainLattice land) {
        int n = xs.length;
        double[] s = arc(xs, zs);
        double len = s[n - 1];
        if (len < 8) {
            return new double[][] {xs, zs};
        }
        double flat = clamp(1 - (start - end) / len / 0.2, 0.15, 1);
        double amp = Math.min(SWING, 0.8 + 1.2 * half) * flat * swing;
        double wave = 14 + 6 * half;
        double phase = Seeded.unit(Seeded.mix(hash, 0x4D)) * 2 * Math.PI;
        double ease = Math.min(wave / 2, len / 3);
        double[] off = new double[n];
        double[] nx = new double[n];
        double[] nz = new double[n];
        for (int i = 0; i < n; i++) {
            int p = Math.max(0, i - 1);
            int q = Math.min(n - 1, i + 1);
            double tx = xs[q] - xs[p];
            double tz = zs[q] - zs[p];
            double tl = Math.max(1e-9, Math.hypot(tx, tz));
            nx[i] = -tz / tl;
            nz[i] = tx / tl;
            double o = amp * Math.sin(2 * Math.PI * s[i] / wave + phase) * taper(s[i], len, ease);
            double base = land.height(xs[i], zs[i]);
            for (int t = 0; t < 4 && Math.abs(o) > 0.25 && land.height(xs[i] + nx[i] * o, zs[i] + nz[i] * o) > base + 1.5; t++) {
                o *= 0.6;
            }
            off[i] = o;
        }
        smooth(off, 4);
        smooth(off, 4);
        off[0] = 0;
        off[n - 1] = 0;
        double[] wx = new double[n];
        double[] wz = new double[n];
        for (int i = 0; i < n; i++) {
            wx[i] = xs[i] + nx[i] * off[i];
            wz[i] = zs[i] + nz[i] * off[i];
        }
        return resample(wx, wz);
    }

    /**
     * The water top along a path: the ground's, never rising, held between start and end, ramped into the end. Where
     * the land falls steeply the ground is read for itself rather than from the lattice, which blurs a cliff into a
     * ramp, so the water holds to the lip and falls from it.
     */
    private static int[] profile(double[] xs, double[] zs, double[] s, int start, int end, TerrainLattice land) {
        int n = xs.length;
        double len = s[n - 1];
        double[] ground = new double[n];
        for (int i = 0; i < n; i++) {
            ground[i] = land.height(xs[i], zs[i]);
        }
        smooth(ground, 6);
        boolean[] steep = new boolean[n];
        for (int i = 0; i < n; i++) {
            int p = Math.max(0, i - 4);
            int q = Math.min(n - 1, i + 4);
            if ((ground[p] - ground[q]) / Math.max(1e-9, s[q] - s[p]) > STEEP) {
                java.util.Arrays.fill(steep, Math.max(0, i - LIP), Math.min(n, i + LIP + 1), true);
            }
        }
        long read = Long.MIN_VALUE;
        int at = 0;
        for (int i = 0; i < n; i++) {
            if (steep[i]) {
                long column = ((long) Math.floor(xs[i]) << 32) ^ ((long) Math.floor(zs[i]) & 0xffffffffL);
                if (column != read) { // samples half a block apart mostly share a column
                    read = column;
                    at = land.exact(xs[i], zs[i]);
                }
                ground[i] = at;
            }
        }
        int[] w = new int[n];
        int run = start;
        for (int i = 0; i < n; i++) {
            run = Math.min(run, (int) Math.round(ground[i]));
            int ramp = end + (int) Math.floor((len - s[i]) / RAMP);
            w[i] = Math.max(end, Math.min(run, ramp));
        }
        return w;
    }

    /** Distance along a path at each point. */
    private static double[] arc(double[] xs, double[] zs) {
        double[] s = new double[xs.length];
        for (int i = 1; i < xs.length; i++) {
            s[i] = s[i - 1] + Math.hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1]);
        }
        return s;
    }

    /** A path redrawn with points every {@link #SAMPLE} blocks, keeping both ends exactly. */
    private static double[][] resample(double[] xs, double[] zs) {
        double[] s = arc(xs, zs);
        int last = xs.length - 1;
        double len = s[last];
        int n = Math.max(2, (int) Math.ceil(len / SAMPLE) + 1);
        double[] ox = new double[n];
        double[] oz = new double[n];
        int seg = 0;
        for (int i = 0; i < n; i++) {
            double t = len * i / (n - 1);
            while (seg < last - 1 && s[seg + 1] < t) {
                seg++;
            }
            double span = s[seg + 1] - s[seg];
            double f = span < 1e-12 ? 0 : (t - s[seg]) / span;
            ox[i] = xs[seg] + (xs[seg + 1] - xs[seg]) * f;
            oz[i] = zs[seg] + (zs[seg + 1] - zs[seg]) * f;
        }
        ox[0] = xs[0];
        oz[0] = zs[0];
        ox[n - 1] = xs[last];
        oz[n - 1] = zs[last];
        return new double[][] {ox, oz};
    }

    /** One pass of corner cutting, keeping both ends. */
    private static double[][] chaikin(double[] xs, double[] zs) {
        int n = xs.length;
        if (n < 3) {
            return new double[][] {xs, zs};
        }
        double[] ox = new double[2 * (n - 1) + 2];
        double[] oz = new double[ox.length];
        int m = 0;
        ox[m] = xs[0];
        oz[m++] = zs[0];
        for (int i = 0; i < n - 1; i++) {
            ox[m] = 0.75 * xs[i] + 0.25 * xs[i + 1];
            oz[m++] = 0.75 * zs[i] + 0.25 * zs[i + 1];
            ox[m] = 0.25 * xs[i] + 0.75 * xs[i + 1];
            oz[m++] = 0.25 * zs[i] + 0.75 * zs[i + 1];
        }
        ox[m] = xs[n - 1];
        oz[m++] = zs[n - 1];
        return new double[][] {ox, oz};
    }

    /** A moving average over r points either side, in place. */
    private static void smooth(double[] v, int r) {
        int n = v.length;
        double[] sum = new double[n + 1];
        for (int i = 0; i < n; i++) {
            sum[i + 1] = sum[i] + v[i];
        }
        for (int i = 0; i < n; i++) {
            int lo = Math.max(0, i - r);
            int hi = Math.min(n, i + r + 1);
            v[i] = (sum[hi] - sum[lo]) / (hi - lo);
        }
    }

    /** 0 at either end of a run, rising smoothly to 1 over ease blocks. */
    private static double taper(double s, double len, double ease) {
        double t = clamp(Math.min(s, len - s) / Math.max(1e-9, ease), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double toSegment(double px, double pz, double[] a, double[] b) {
        double dx = b[0] - a[0];
        double dz = b[1] - a[1];
        double l2 = dx * dx + dz * dz;
        double t = l2 < 1e-12 ? 0 : clamp(((px - a[0]) * dx + (pz - a[1]) * dz) / l2, 0, 1);
        return Math.hypot(px - a[0] - t * dx, pz - a[1] - t * dz);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
