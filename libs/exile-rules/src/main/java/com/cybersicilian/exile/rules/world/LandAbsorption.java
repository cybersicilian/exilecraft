package com.cybersicilian.exile.rules.world;

/**
 * How much air the land takes out of a chunk (Factorio's absorption; #1115, design-calls-factory-games row 9). The
 * surface is sampled, never ticked: a few columns in a grid over the chunk, each column's top block read for its
 * rate (leaves and grass high, water middling, sand, stone and built ground low), and the chunk absorbs the mean.
 * Rates are air per minute for a chunk wholly of that surface, so a forest beside a furnace soaks most of its smoke
 * and felling it lets the smog build.
 */
public final class LandAbsorption {
    private LandAbsorption() {}

    /** Columns sampled along each side of a chunk: 4 by 4, sixteen reads per chunk. */
    public static final int PER_SIDE = 4;

    /** The in-chunk offsets (0..15) of the sampled columns along one side: the centres of {@code perSide} strips. */
    public static int[] offsets(int perSide) {
        int n = Math.max(1, Math.min(16, perSide));
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = (int) ((i + 0.5) * 16 / n);
        return out;
    }

    /** A chunk's rate (per minute) from its samples' rates, each standing for an equal share; 0 with no samples. */
    public static double chunkRate(double[] sampleRates) {
        if (sampleRates.length == 0) return 0;
        double sum = 0;
        for (double r : sampleRates) sum += Math.max(0, r);
        return sum / sampleRates.length;
    }
}
