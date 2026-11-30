package com.cybersicilian.exile.rules.world;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongToDoubleFunction;

/**
 * Regional air pollution on a grid of chunks (design bible: Finite world, Pollution). One step adds each cell's net
 * emission (negative scrubs, never below zero), spreads a share of every cell to its four neighbours, lets the land
 * under each cell absorb a flat amount (see {@link LandAbsorption}), then decays everything exponentially. Spreading
 * conserves the total; only absorption, decay and scrubbing remove it. Cells are keyed by
 * {@link #key(int, int)}, the same packing as Minecraft's {@code ChunkPos.toLong}. Plain data in, plain data out:
 * every number is a parameter, and the map is sparse (cells at or below {@code prune} are dropped).
 */
public final class AirModel {
    private AirModel() {}

    /**
     * @param halfLifeSeconds seconds for a cell's air to halve with no emission (0 or less: no decay)
     * @param stepSeconds     seconds one {@link #step} stands for
     * @param spread          share of a cell that leaves per step, split evenly over the four neighbours (0..1)
     * @param prune           cells at or below this are removed, which keeps the map sparse
     */
    public record Params(double halfLifeSeconds, double stepSeconds, double spread, double prune) {
        public Params {
            spread = Math.max(0, Math.min(1, spread));
            prune = Math.max(0, prune);
        }

        /** The share of air that survives decay in one step. */
        public double retained() {
            return halfLifeSeconds <= 0 ? 1.0 : Math.pow(0.5, stepSeconds / halfLifeSeconds);
        }

        /** Converts an emission in units per minute to units per step. */
        public double perStep(double perMinute) { return perMinute * stepSeconds / 60.0; }
    }

    public static long key(int x, int z) { return (x & 0xFFFFFFFFL) | ((z & 0xFFFFFFFFL) << 32); }

    public static int x(long key) { return (int) key; }

    public static int z(long key) { return (int) (key >> 32); }

    /** One step with no land absorption. */
    public static Map<Long, Double> step(Map<Long, Double> air, Map<Long, Double> emission, Params p) {
        return step(air, emission, k -> 0, p);
    }

    /**
     * One step. {@code emission} is air added per step per cell (negative scrubs); {@code absorbed} is the air the
     * land under a cell takes out per step (asked once per cell after spreading, never below zero); neither map is
     * modified.
     */
    public static Map<Long, Double> step(Map<Long, Double> air, Map<Long, Double> emission, LongToDoubleFunction absorbed,
                                         Params p) {
        Map<Long, Double> cur = new HashMap<>(air);
        emission.forEach((k, e) -> cur.merge(k, e, Double::sum));
        Map<Long, Double> next = new HashMap<>();
        double keep = 1.0 - p.spread(), share = p.spread() / 4.0, retained = p.retained();
        cur.forEach((k, raw) -> {
            double v = Math.max(0, raw);
            if (v <= 0) return;
            int x = x(k), z = z(k);
            next.merge(k, v * keep, Double::sum);
            next.merge(key(x + 1, z), v * share, Double::sum);
            next.merge(key(x - 1, z), v * share, Double::sum);
            next.merge(key(x, z + 1), v * share, Double::sum);
            next.merge(key(x, z - 1), v * share, Double::sum);
        });
        next.replaceAll((k, v) -> Math.max(0, v - Math.max(0, absorbed.applyAsDouble(k))) * retained);
        next.values().removeIf(v -> v <= p.prune());
        return next;
    }

    /** The sum over every cell. */
    public static double total(Map<Long, Double> air) {
        double t = 0;
        for (double v : air.values()) t += v;
        return t;
    }

    /** The mean of the (2r+1) squared cells around a cell, counting empty cells as clean. */
    public static double mean(Map<Long, Double> air, int cx, int cz, int radius) {
        int r = Math.max(0, radius);
        double sum = 0;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) sum += air.getOrDefault(key(cx + dx, cz + dz), 0.0);
        return sum / ((2.0 * r + 1) * (2.0 * r + 1));
    }
}
