package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.world.SurfaceMetric;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Lays out a road the way people would walk it (Ian, 1 Dec 2026: "have roads meander around the terrain"). A* over
 * a grid of {@link #CELL}-block cells between two points: climbing costs by the square of the rise, so roads go round
 * hills and follow valleys; water costs a lot, so roads skirt lakes and cross rivers where they are narrow; and a
 * gentle noise on the ground's cost lets even a road on flat land wander instead of running ruler-straight. The cell
 * path is then smoothed and cut into points {@link Route#SPACING} blocks apart. No Minecraft types: the ground comes
 * through {@link Terrain}.
 *
 * <p>Step costs and the heuristic count true lengths through a {@link SurfaceMetric} (#1617): on the overworld's sphere
 * a step along the rim covers less ground than its map length, so a road there runs as straight on the ball as one
 * near the Foundry. The bends, the smoothing and the points stay in map blocks: they are what a walker sees.
 */
public final class RoutePlanner {
    /** What the planner needs to know about the ground. Called off the server thread. */
    public interface Terrain {
        /** Height of the ground (not water) at a column. */
        int height(int x, int z);

        /** Is the column under water? */
        boolean water(int x, int z);
    }

    /** Blocks per grid cell. */
    public static final int CELL = 8;
    /** Cost per block of rise squared, per cell step: a 4-block climb over 8 blocks costs as much as 16 blocks of road. */
    static final double CLIMB = 1.0;
    /** Extra cost of a water cell (a bridge span); a river two cells wide is worth a detour of about 100 blocks. */
    static final double WATER = 6.0 * CELL;
    /** How much the ground's noise adds to a step (0 to this, as a share of its length): small preferences. */
    static final double WANDER = 0.3;
    /** Blocks between wander noise points: bends come about this far apart. */
    static final int WANDER_SCALE = 64;
    /** Widest sideways swing of a bend, in blocks, and as a share of the road's length (short roads bend less). */
    static final double MEANDER = 18, MEANDER_SHARE = 0.05;
    /** Blocks walked per bend (one swing out and back). */
    static final double BEND = 160;
    /** Most a bend may climb or drop from the A* line, in blocks; it shrinks to fit, or the line is kept. */
    static final int BEND_RISE = 3;
    /** Most cells expanded before giving up on a route (the caller falls back to a straight line). */
    static final int MAX_EXPANDED = 60_000;
    /**
     * Water crossed in one stretch longer than this, in blocks, is open sea (#1950): wider than any river a plank
     * bridge spans, so the link is a sea lane that boats carry and nobody paves.
     */
    public static final int SEA_SPAN = 48;

    private RoutePlanner() {
    }

    /** The road from (ax, az) to (bx, bz) on flat ground; a straight route when no path is found in the search limit. */
    public static Route plan(int ax, int az, int bx, int bz, Terrain terrain, long seed) {
        return plan(ax, az, bx, bz, terrain, SurfaceMetric.FLAT, seed);
    }

    /** The road from (ax, az) to (bx, bz), with lengths counted on the ground the map stands for. */
    public static Route plan(int ax, int az, int bx, int bz, Terrain terrain, SurfaceMetric metric, long seed) {
        double dist = Math.hypot(bx - ax, bz - az);
        if (dist < CELL * 3) return Route.straight(ax, az, bx, bz);
        int margin = (int) Math.max(64, dist * 0.35);
        Grid g = new Grid(Math.min(ax, bx) - margin, Math.min(az, bz) - margin, Math.max(ax, bx) + margin,
                Math.max(az, bz) + margin, terrain, metric, seed);
        List<int[]> cells = search(g, g.cellX(ax), g.cellZ(az), g.cellX(bx), g.cellZ(bz));
        if (cells == null) return Route.straight(ax, az, bx, bz);
        List<double[]> points = new ArrayList<>(cells.size() + 2);
        points.add(new double[] {ax, az});
        for (int i = 1; i < cells.size() - 1; i++) points.add(new double[] {g.blockX(cells.get(i)[0]), g.blockZ(cells.get(i)[1])});
        points.add(new double[] {bx, bz});
        return resample(chaikin(meander(chaikin(points), terrain, seed)));
    }

    /**
     * Does the route cross open sea: more than {@link #SEA_SPAN} blocks of water in one stretch, counted along it
     * between route points that are both over water? Reads the ground once per route point.
     */
    public static boolean crossesSea(Route route, Terrain terrain) {
        double run = 0;
        boolean wet = terrain.water(route.x(0), route.z(0));
        for (int i = 1; i < route.size(); i++) {
            boolean here = terrain.water(route.x(i), route.z(i));
            run = wet && here ? run + Math.hypot(route.x(i) - route.x(i - 1), route.z(i) - route.z(i - 1)) : 0;
            if (run > SEA_SPAN) return true;
            wet = here;
        }
        return false;
    }

    private static List<int[]> search(Grid g, int sx, int sz, int gx, int gz) {
        Map<Long, Double> cost = new HashMap<>();
        Map<Long, Long> came = new HashMap<>();
        PriorityQueue<double[]> open = new PriorityQueue<>((p, q) -> Double.compare(p[0], q[0]));
        long start = key(sx, sz), goal = key(gx, gz);
        cost.put(start, 0.0);
        open.add(new double[] {g.heuristic(sx, sz, gx, gz), sx, sz});
        int expanded = 0;
        while (!open.isEmpty() && expanded++ < MAX_EXPANDED) {
            double[] top = open.poll();
            int cx = (int) top[1], cz = (int) top[2];
            long at = key(cx, cz);
            if (at == goal) return walkBack(came, start, goal);
            double here = cost.get(at);
            if (top[0] - g.heuristic(cx, cz, gx, gz) > here + 1e-6) continue; // stale entry
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    int nx = cx + dx, nz = cz + dz;
                    if (!g.inside(nx, nz)) continue;
                    double next = here + g.step(cx, cz, nx, nz);
                    long k = key(nx, nz);
                    Double old = cost.get(k);
                    if (old != null && old <= next) continue;
                    cost.put(k, next);
                    came.put(k, at);
                    open.add(new double[] {next + g.heuristic(nx, nz, gx, gz), nx, nz});
                }
            }
        }
        return null;
    }

    private static List<int[]> walkBack(Map<Long, Long> came, long start, long goal) {
        List<int[]> out = new ArrayList<>();
        for (long at = goal; ; at = came.get(at)) {
            out.add(new int[] {(int) (at >> 32), (int) at});
            if (at == start) break;
        }
        java.util.Collections.reverse(out);
        return out;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    /**
     * Swings the line sideways in long, gentle bends (Ian: roads meander), fading out at both ends so the road still
     * meets each town. A bend is shrunk where it would reach water or climb more than {@link #BEND_RISE} off the
     * A* line, so it never undoes what the search avoided.
     */
    static List<double[]> meander(List<double[]> line, Terrain terrain, long seed) {
        double total = 0;
        double[] along = new double[line.size()];
        for (int i = 1; i < line.size(); i++) {
            total += Math.hypot(line.get(i)[0] - line.get(i - 1)[0], line.get(i)[1] - line.get(i - 1)[1]);
            along[i] = total;
        }
        double amp = Math.min(MEANDER, total * MEANDER_SHARE);
        if (amp < 2) return line;
        double phase = (seed & 0xffff) / 65536.0 * Math.PI * 2;
        List<double[]> out = new ArrayList<>(line.size());
        for (int i = 0; i < line.size(); i++) {
            double[] p = line.get(i);
            if (i == 0 || i == line.size() - 1) {
                out.add(p);
                continue;
            }
            double[] prev = line.get(i - 1), next = line.get(i + 1);
            double dx = next[0] - prev[0], dz = next[1] - prev[1], len = Math.hypot(dx, dz);
            if (len <= 0) {
                out.add(p);
                continue;
            }
            double f = along[i] / total;
            double t = along[i] / BEND * Math.PI * 2 + phase;
            // Two waves of different length, so bends don't repeat like a sine.
            double swing = amp * Math.sin(Math.PI * f) * (0.7 * Math.sin(t) + 0.3 * Math.sin(t * 2.3 + 1.7));
            double nx = -dz / len, nz = dx / len;
            int h0 = terrain.height((int) Math.round(p[0]), (int) Math.round(p[1]));
            double[] moved = p;
            for (double k = 1; k > 0.2; k *= 0.5) {
                double x = p[0] + nx * swing * k, z = p[1] + nz * swing * k;
                int ix = (int) Math.round(x), iz = (int) Math.round(z);
                if (!terrain.water(ix, iz) && Math.abs(terrain.height(ix, iz) - h0) <= BEND_RISE) {
                    moved = new double[] {x, z};
                    break;
                }
            }
            out.add(moved);
        }
        return out;
    }

    /** Cuts each corner a quarter of the way in: the grid's 45-degree steps become curves. Keeps the ends. */
    static List<double[]> chaikin(List<double[]> in) {
        if (in.size() < 3) return in;
        List<double[]> out = new ArrayList<>(in.size() * 2);
        out.add(in.get(0));
        for (int i = 0; i < in.size() - 1; i++) {
            double[] p = in.get(i), q = in.get(i + 1);
            if (i > 0) out.add(new double[] {0.75 * p[0] + 0.25 * q[0], 0.75 * p[1] + 0.25 * q[1]});
            if (i < in.size() - 2) out.add(new double[] {0.25 * p[0] + 0.75 * q[0], 0.25 * p[1] + 0.75 * q[1]});
        }
        out.add(in.get(in.size() - 1));
        return out;
    }

    /** Points every {@link Route#SPACING} blocks along the line, ends included. */
    static Route resample(List<double[]> line) {
        List<int[]> points = new ArrayList<>();
        points.add(new int[] {(int) Math.round(line.get(0)[0]), (int) Math.round(line.get(0)[1])});
        double carry = 0;
        for (int i = 1; i < line.size(); i++) {
            double[] p = line.get(i - 1), q = line.get(i);
            double seg = Math.hypot(q[0] - p[0], q[1] - p[1]);
            double t = Route.SPACING - carry;
            while (t <= seg) {
                double f = t / seg;
                points.add(new int[] {(int) Math.round(p[0] + (q[0] - p[0]) * f), (int) Math.round(p[1] + (q[1] - p[1]) * f)});
                t += Route.SPACING;
            }
            carry = seg - (t - Route.SPACING);
        }
        double[] end = line.get(line.size() - 1);
        int[] last = points.get(points.size() - 1);
        int ex = (int) Math.round(end[0]), ez = (int) Math.round(end[1]);
        if (last[0] != ex || last[1] != ez) points.add(new int[] {ex, ez});
        if (points.size() < 2) points.add(new int[] {ex, ez});
        return Route.of(points);
    }

    /** The search area: cell coordinates relative to its corner, with the ground sampled once per cell. */
    private static final class Grid {
        final int minX, minZ, w, h;
        final Terrain terrain;
        final SurfaceMetric metric;
        final long seed;
        final Map<Long, int[]> samples = new HashMap<>();

        Grid(int x0, int z0, int x1, int z1, Terrain terrain, SurfaceMetric metric, long seed) {
            this.minX = x0;
            this.minZ = z0;
            this.w = (x1 - x0) / CELL + 1;
            this.h = (z1 - z0) / CELL + 1;
            this.terrain = terrain;
            this.metric = metric;
            this.seed = seed;
        }

        int cellX(int x) {
            return Math.max(0, Math.min(w - 1, Math.floorDiv(x - minX, CELL)));
        }

        int cellZ(int z) {
            return Math.max(0, Math.min(h - 1, Math.floorDiv(z - minZ, CELL)));
        }

        int blockX(int cx) {
            return minX + cx * CELL + CELL / 2;
        }

        int blockZ(int cz) {
            return minZ + cz * CELL + CELL / 2;
        }

        boolean inside(int cx, int cz) {
            return cx >= 0 && cz >= 0 && cx < w && cz < h;
        }

        /** {height, water ? 1 : 0} at a cell's centre. */
        int[] sample(int cx, int cz) {
            return samples.computeIfAbsent(key(cx, cz), k -> {
                int x = blockX(cx), z = blockZ(cz);
                return new int[] {terrain.height(x, z), terrain.water(x, z) ? 1 : 0};
            });
        }

        /**
         * The ground between a cell and the goal, as the crow flies: never more than the real cost, since every step
         * costs at least its true length.
         */
        double heuristic(int x, int z, int gx, int gz) {
            return metric.bound(blockX(x), blockZ(z), blockX(gx), blockZ(gz));
        }

        double step(int cx, int cz, int nx, int nz) {
            double len = metric.step(blockX(cx), blockZ(cz), (nx - cx) * CELL, (nz - cz) * CELL);
            int[] a = sample(cx, cz), b = sample(nx, nz);
            double rise = b[0] - a[0];
            double c = len * (1 + WANDER * wander(blockX(nx), blockZ(nz))) + CLIMB * rise * rise;
            if (b[1] == 1) c += WATER;
            return c;
        }

        /** Smooth value noise 0..1 over the ground, fixed per world seed. */
        double wander(int x, int z) {
            double fx = (double) x / WANDER_SCALE, fz = (double) z / WANDER_SCALE;
            int ix = (int) Math.floor(fx), iz = (int) Math.floor(fz);
            double tx = smooth(fx - ix), tz = smooth(fz - iz);
            double top = lerp(hash(ix, iz), hash(ix + 1, iz), tx), bottom = lerp(hash(ix, iz + 1), hash(ix + 1, iz + 1), tx);
            return lerp(top, bottom, tz);
        }

        private double hash(int x, int z) {
            long v = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
            v ^= v >>> 33;
            v *= 0xFF51AFD7ED558CCDL;
            v ^= v >>> 33;
            return (v >>> 11) / (double) (1L << 53);
        }

        private static double smooth(double t) {
            return t * t * (3 - 2 * t);
        }

        private static double lerp(double a, double b, double t) {
            return a + (b - a) * t;
        }
    }
}
