package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * A sky settlement as a cluster of isles (#3589, docs/sky-cities.md § The isles; Ian, 2026-12-18: "structures on
 * multiple islands joined by sky bridges"). The town is planned on level ground as any town is, then every building
 * gets an isle of its own ({@link SkyIsle#fit} round its footprint), the isles are pushed apart until open sky
 * lies between them, each is set a little higher or lower than the one it hangs from, and they are joined into one
 * tree of {@link SkyBridge}s from the hall's isle. The isle furthest from the hall keeps the dock, facing out. Pure:
 * generation, its test and the preview read the same plan.
 */
public final class SkyCluster {
    /** Open sky kept between two isles' reaches at least, and how much more a pair may get. */
    static final int GAP = 6, GAP_MORE = 7;
    /** How far above or below the hall's isle any isle may stand, and the most one step along a bridge changes. */
    static final int RISE = 4, STEP = 3;
    /** The shallowest an isle hangs. */
    static final int LEAST_DEPTH = 5;
    static final int ROUNDS = 80;

    /** One building's isle, and how far its building moved from where the town plan put it. */
    public record Part(SkyIsle isle, int dx, int dy, int dz) {
    }

    /** The cluster: an isle per building (the hall's first), the bridges, and which isle keeps the dock on which side. */
    public record Plan(List<Part> parts, List<SkyBridge> bridges, int dock, int side) {
    }

    private SkyCluster() {
    }

    /**
     * The cluster for these footprints ({minX, minZ, maxX, maxZ} each, the hall's first). Every isle keeps
     * {@code margin} round its building; the hall's reaches at least {@code hall} each way, room for the town to
     * grow; none hangs deeper than {@code depth}. {@code floor} is the hall isle's first open block.
     */
    public static Plan plan(List<int[]> rects, int margin, int hall, int depth, int floor, long seed) {
        int n = rects.size();
        double[] px = new double[n], pz = new double[n], reach = new double[n];
        int[] a = new int[n], b = new int[n];
        for (int i = 0; i < n; i++) {
            int[] r = rects.get(i);
            px[i] = (r[0] + r[2]) / 2;
            pz[i] = (r[1] + r[3]) / 2;
            int least = i == 0 ? hall : 0;
            a[i] = Math.max(least, (int) Math.ceil((r[2] - r[0] + 1) / 2.0 * Math.sqrt(2)) + margin);
            b[i] = Math.max(least, (int) Math.ceil((r[3] - r[1] + 1) / 2.0 * Math.sqrt(2)) + margin);
            reach[i] = Math.max(a[i], b[i]) * (1 + SkyIsle.CAPES);
        }
        double[] cx = px.clone(), cz = pz.clone();
        // Push the isles apart until each pair has its gap; the hall's isle stays where it is.
        for (int round = 0; round < ROUNDS; round++) {
            boolean moved = false;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    double dx = px[j] - px[i], dz = pz[j] - pz[i], d = Math.hypot(dx, dz);
                    double need = reach[i] + reach[j] + GAP + Math.floorMod(mix(seed, i, j), GAP_MORE);
                    if (d >= need) continue;
                    if (d < 0.01) {
                        double angle = Math.floorMod(mix(seed, j, i), 360) * Math.PI / 180;
                        dx = Math.cos(angle);
                        dz = Math.sin(angle);
                        d = 1;
                    }
                    double push = need - d, share = i == 0 ? 1 : 0.5;
                    px[j] += dx / d * push * share;
                    pz[j] += dz / d * push * share;
                    if (i != 0) {
                        px[i] -= dx / d * push * 0.5;
                        pz[i] -= dz / d * push * 0.5;
                    }
                    moved = true;
                }
            }
            if (!moved) break;
        }
        // One tree of bridges from the hall's isle, each isle joined to the nearest already joined (Prim).
        int[] parent = new int[n], dy = new int[n];
        boolean[] in = new boolean[n];
        List<Integer> order = new ArrayList<>();
        in[0] = true;
        order.add(0);
        SplittableRandom rng = new SplittableRandom(seed ^ 0x5C1F5L);
        while (order.size() < n) {
            int best = -1, from = -1;
            double least = Double.MAX_VALUE;
            for (int i : order) {
                for (int j = 0; j < n; j++) {
                    if (in[j]) continue;
                    double w = Math.hypot(px[j] - px[i], pz[j] - pz[i]) - reach[i] - reach[j];
                    if (w < least) {
                        least = w;
                        best = j;
                        from = i;
                    }
                }
            }
            in[best] = true;
            order.add(best);
            parent[best] = from;
            int step = Math.min(STEP, Math.max(0, (int) least / 3));   // a short bridge stays nearly level
            dy[best] = Math.max(-RISE, Math.min(RISE, dy[from] + rng.nextInt(2 * step + 1) - step));
        }
        List<Part> parts = new ArrayList<>();
        int dock = 0;
        double far = -1;
        for (int i = 0; i < n; i++) {
            int[] r = rects.get(i);
            int mx = (int) Math.round(px[i] - cx[i]), mz = (int) Math.round(pz[i] - cz[i]);
            int deep = Math.max(LEAST_DEPTH, Math.min(depth, Math.min(a[i], b[i]) / 2));
            parts.add(new Part(SkyIsle.fit(r[0] + mx, r[1] + mz, r[2] + mx, r[3] + mz, margin, i == 0 ? hall : 0, floor + dy[i],
                    deep, seed + i * 0x9E3779B97F4A7C15L), mx, dy[i], mz));
            double out = Math.hypot(px[i] - px[0], pz[i] - pz[0]) + reach[i];
            if (out > far) {
                far = out;
                dock = i;
            }
        }
        List<SkyBridge> bridges = new ArrayList<>();
        for (int k = 1; k < order.size(); k++) {
            int j = order.get(k);
            bridges.add(SkyBridge.between(parts.get(parent[j]).isle(), parts.get(j).isle()));
        }
        // The dock faces out from the hall: 0 south (+z), 1 west (-x), 2 north (-z), 3 east (+x), as Direction's 2D values.
        double ox = px[dock] - px[0], oz = pz[dock] - pz[0];
        int side = dock == 0 ? (int) (seed >>> 32 & 3) : Math.abs(ox) > Math.abs(oz) ? (ox > 0 ? 3 : 1) : (oz > 0 ? 0 : 2);
        return new Plan(List.copyOf(parts), List.copyOf(bridges), dock, side);
    }

    private static int mix(long seed, int i, int j) {
        long h = seed ^ i * 0x9E3779B97F4A7C15L ^ j * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        return (int) (h >>> 33);
    }
}
