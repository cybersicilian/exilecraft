package com.cybersicilian.exile_wilderness.world.sky;

/**
 * How much cloud the layer holds over a point of the overworld's sky (docs/welkin.md, "The cloud layer"), pure so the
 * unit tests hold it without the game. Over the lowlands the layer is broken, by a slow noise that drifts east, so the
 * sun still comes through. Over every mountain that reaches the layer it is closed, and closed far enough round it
 * ({@link #reach}) that no line of sight from under the layer passes it to where the overworld stops.
 */
public final class CloudCover {
    /** Blocks across the noise's broad and fine features. */
    static final double BROAD = 384;
    static final double FINE = 96;
    /** Noise between these goes from open sky to closed cloud: about two thirds of the lowland sky is cloud. */
    static final float OPEN = 0.34f;
    static final float CLOSED = 0.5f;
    /** Blocks over which the closed cloud round a mountain thins into the broken layer. */
    public static final float THIN_OUT = 96f;
    /** The octagonal distance's most over a true distance: 1 / cos(22.5°). */
    static final float OCTAGON = 1.0824f;
    private static final float DIAGONAL = (float) Math.sqrt(2);

    private CloudCover() {
    }

    /** The broken layer's cover over (x, z), 0 for open sky to 1 for closed cloud; {@code drift} blocks east. */
    public static float broken(double x, double z, double drift) {
        double east = x - drift;
        double n = 0.7 * noise(east / BROAD, z / BROAD, 0x5EED1L) + 0.3 * noise(east / FINE, z / FINE, 0x5EED2L);
        return DeckRules.closed(n, OPEN, CLOSED);
    }

    /** The cover a mountain lends a point {@code blocks} from it, with the layer closed out to {@code reach}. */
    public static float lent(float blocks, float reach) {
        return 1 - DeckRules.closed(blocks, reach, reach + THIN_OUT);
    }

    /** Vary only the outer fade: the guaranteed closed region remains intact around the mountain. */
    public static float lent(float blocks, float reach, double x, double z) {
        float billows = (float) noise(x / FINE, z / FINE, 0x5EED4L);
        return lent(Math.max(reach, blocks - billows * THIN_OUT), reach);
    }

    /**
     * Blocks of closed cloud round a chunk whose ground reaches the layer, for a camera whose fog ends at {@code far}
     * in open air. Under the layer, a line from the eye to a point at the overworld's top {@code d} blocks away crosses
     * the underside {@code d (top - base) / (top - eye)} short of that point; with the eye at most at
     * {@link Welkin#FOG_BELOW} while the fog is open, and {@code d} at most {@code far}, this is the furthest. Above
     * it the fog closes faster than the line shortens. A chunk's breadth more covers the chunk itself.
     */
    public static float reach(float far) {
        float top = Welkin.OVERWORLD_TOP;
        return far * (top - Welkin.DECK_BASE) / (top - Welkin.FOG_BELOW) + 16;
    }

    /**
     * Blocks between two points whose chunks are {@code chunks} apart by {@link #distances}: never more than the true
     * distance, wherever in their chunks the points lie (each is at most half a chunk's diagonal from its middle).
     */
    public static float blocksApart(float chunks) {
        return Math.max(0f, chunks * 16 / OCTAGON - 16 * 1.5f);
    }

    /**
     * Distances, in cells, from every cell of a {@code size} by {@code size} grid to the nearest {@code tall} cell, by
     * the octagonal (chamfer) distance: never short of the true distance, and at most {@link #OCTAGON} times it.
     * Cells with no tall cell anywhere get {@link Float#POSITIVE_INFINITY}. Row-major: cell (i, j) is
     * {@code i * size + j}.
     */
    public static void distances(boolean[] tall, int size, float[] out) {
        for (int k = 0; k < size * size; k++) {
            out[k] = tall[k] ? 0f : Float.POSITIVE_INFINITY;
        }
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                int k = i * size + j;
                float d = out[k];
                if (i > 0) {
                    d = Math.min(d, out[k - size] + 1);
                    if (j > 0) {
                        d = Math.min(d, out[k - size - 1] + DIAGONAL);
                    }
                    if (j < size - 1) {
                        d = Math.min(d, out[k - size + 1] + DIAGONAL);
                    }
                }
                if (j > 0) {
                    d = Math.min(d, out[k - 1] + 1);
                }
                out[k] = d;
            }
        }
        for (int i = size - 1; i >= 0; i--) {
            for (int j = size - 1; j >= 0; j--) {
                int k = i * size + j;
                float d = out[k];
                if (i < size - 1) {
                    d = Math.min(d, out[k + size] + 1);
                    if (j > 0) {
                        d = Math.min(d, out[k + size - 1] + DIAGONAL);
                    }
                    if (j < size - 1) {
                        d = Math.min(d, out[k + size + 1] + DIAGONAL);
                    }
                }
                if (j < size - 1) {
                    d = Math.min(d, out[k + 1] + 1);
                }
                out[k] = d;
            }
        }
    }

    /** Value noise in [0, 1], smooth between whole-number lattice points. */
    static double noise(double x, double z, long seed) {
        long x0 = (long) Math.floor(x);
        long z0 = (long) Math.floor(z);
        double fx = smooth(x - x0);
        double fz = smooth(z - z0);
        double a = lattice(x0, z0, seed);
        double b = lattice(x0 + 1, z0, seed);
        double c = lattice(x0, z0 + 1, seed);
        double d = lattice(x0 + 1, z0 + 1, seed);
        return lerp(lerp(a, b, fx), lerp(c, d, fx), fz);
    }

    private static double lattice(long x, long z, long seed) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h = (h ^ (h >>> 31)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
