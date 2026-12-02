package com.cybersicilian.exile_wilderness.world.island;

import java.util.SplittableRandom;

/**
 * One floating island's form, in blocks from its centre: pure maths, no world (IslandShapeTest). The outline is a
 * circle bent by a few slow waves and roughened per column, so no two islands share a silhouette. The top is the
 * island's level with a low crown in the middle, rolling hills on the big ones and a step down at the rim; the
 * underside hangs as a rough cone, deepest under the centre, with the odd spur, the way a clod torn from the ground
 * looks.
 */
public final class IslandShape {
    private static final double[] WAVE_MAX = {0.16, 0.11, 0.07, 0.05};
    /** The widest the waves and roughness can push the outline, as a share of the radius. */
    private static final double REACH_MAX = 1 + 0.16 + 0.11 + 0.07 + 0.05 + 0.05;
    /** Share of columns that carry a spur hanging under the cone. */
    private static final double SPUR_SHARE = 0.04;

    final long seed;
    final int radius;
    final int depth;
    private final double[] amp = new double[WAVE_MAX.length];
    private final double[] phase = new double[WAVE_MAX.length];
    /** Height of the rolling hills on the top: none on small islands, a few blocks on the great ones. */
    private final double hills;

    public IslandShape(long seed, int radius, int depth) {
        this.seed = seed;
        this.radius = Math.max(2, radius);
        this.depth = Math.max(2, depth);
        SplittableRandom r = new SplittableRandom(seed);
        for (int k = 0; k < WAVE_MAX.length; k++) {
            amp[k] = WAVE_MAX[k] * (0.4 + 0.6 * r.nextDouble());
            phase[k] = r.nextDouble() * Math.PI * 2;
        }
        this.hills = Math.max(0, (this.radius - 10) / 8.0);
    }

    /** The farthest any column of the island can lie from its centre, for bounding boxes. */
    public int extent() {
        return (int) Math.ceil(radius * REACH_MAX) + 1;
    }

    /** The most the top can stand over the island's level (crown and hills). */
    public int maxAbove() {
        return 1 + (int) Math.ceil(hills);
    }

    /** The farthest the underside can hang under the island's level (cone and spur). */
    public int maxBelow() {
        return (int) Math.ceil(depth * 1.3 + 2 + depth * 0.35) + 1;
    }

    /** How far a column is towards the rim: 0 at the centre, 1 on the rim; 1 or more is open air. */
    public double reach(double dx, double dz) {
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 0.5) {
            return 0;
        }
        double a = Math.atan2(dz, dx);
        double bend = 1;
        for (int k = 0; k < amp.length; k++) {
            bend += amp[k] * Math.sin((k + 2) * a + phase[k]);
        }
        double rough = 1 + 0.10 * (noise(dx, dz, 3.0, 1) - 0.5);
        return d / (radius * bend * rough);
    }

    public boolean inside(int dx, int dz) {
        return reach(dx, dz) < 1;
    }

    /**
     * The top's height over the island's level at a column inside it: the crown and hills stand up to
     * {@link #maxAbove()}, the rim steps down to -1. Never below 0 away from the rim, so a lake set into the level
     * (inside reach 0.75) always has a bank.
     */
    public int top(int dx, int dz) {
        double t = reach(dx, dz) + 0.12 * (noise(dx, dz, 5.0, 2) - 0.5);
        if (t > 0.9) {
            return -1;
        }
        int crown = t < 0.45 ? 1 : 0;
        double rise = hills * Math.sqrt(Math.max(0, 1 - t)) * noise(dx, dz, Math.max(6, radius / 2.5), 3);
        return crown + (int) Math.round(rise);
    }

    /** How far under the level the underside hangs at a column inside the island: at least 2. */
    public int bottom(int dx, int dz) {
        double t = Math.min(1, reach(dx, dz));
        double cone = depth * Math.pow(1 - t, 1.25) * (0.7 + 0.6 * noise(dx, dz, Math.max(3, radius / 3.0), 4));
        double spur = t < 0.8 && hash(dx, dz, 5) < SPUR_SHARE ? 2 + hash(dx, dz, 6) * depth * 0.35 : 0;
        return Math.max(2, (int) Math.round(cone + spur));
    }

    /** Smooth noise in [0, 1) over this island's seed, at a scale in blocks; salt keeps the uses apart. */
    double noise(double x, double z, double scale, int salt) {
        double fx = x / scale;
        double fz = z / scale;
        int x0 = (int) Math.floor(fx);
        int z0 = (int) Math.floor(fz);
        double u = smooth(fx - x0);
        double v = smooth(fz - z0);
        double a = hash(x0, z0, salt);
        double b = hash(x0 + 1, z0, salt);
        double c = hash(x0, z0 + 1, salt);
        double d = hash(x0 + 1, z0 + 1, salt);
        return lerp(v, lerp(u, a, b), lerp(u, c, d));
    }

    /** A value in [0, 1) fixed by this island's seed, a lattice point and a salt. */
    double hash(int x, int z, int salt) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    /**
     * A lake set into an island's top, from the island's centre: its own centre, radius and depth, and the side it
     * spills over (0 south, 1 west, 2 north, 3 east, as Minecraft's 2D directions; -1 keeps it). The bed is a bowl,
     * deepest in the middle, with a ragged shore.
     */
    public record Lake(int cx, int cz, int radius, int depth, int spill) {
        /** Water depth at a column (0 off the lake). */
        public int depthAt(IslandShape island, int dx, int dz) {
            double shore = radius * (1 + 0.15 * (island.noise(dx, dz, 3.0, 7) - 0.5));
            double q = Math.hypot(dx - cx, dz - cz) / shore;
            if (q >= 1) {
                return 0;
            }
            return Math.max(1, (int) Math.round(depth * (1 - q * q)));
        }

        /** Whether a lake of this radius at (cx, cz) keeps a bank all round on this island. */
        public static boolean fits(IslandShape island, int cx, int cz, int radius) {
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                double r = radius * 1.15 + 1;
                if (island.reach(cx + r * Math.cos(a), cz + r * Math.sin(a)) >= 0.75) {
                    return false;
                }
            }
            return true;
        }
    }
}
