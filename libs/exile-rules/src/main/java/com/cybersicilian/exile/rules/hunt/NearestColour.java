package com.cybersicilian.exile.rules.hunt;

/**
 * Picks the palette colour nearest a given one, by the "redmean" weighted distance (close to how the eye judges RGB).
 * A hunt banner takes its field and charge from the species' spawn-egg colours, snapped to the sixteen dyes.
 */
public final class NearestColour {
    private NearestColour() {}

    /**
     * The index in {@code palette} (0xRRGGBB values; any alpha is ignored) nearest {@code rgb}, skipping index
     * {@code skip} (pass -1 to skip none). Returns -1 for an empty palette.
     */
    public static int nearest(int rgb, int[] palette, int skip) {
        int best = -1;
        long bestDist = Long.MAX_VALUE;
        for (int i = 0; i < palette.length; i++) {
            if (i == skip) continue;
            long d = distance(rgb, palette[i]);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        return best;
    }

    /** Squared redmean distance between two 0xRRGGBB colours, scaled by 256. */
    public static long distance(int a, int b) {
        int r1 = (a >> 16) & 0xFF, g1 = (a >> 8) & 0xFF, b1 = a & 0xFF;
        int r2 = (b >> 16) & 0xFF, g2 = (b >> 8) & 0xFF, b2 = b & 0xFF;
        long rMean = (r1 + r2) / 2;
        long dr = r1 - r2, dg = g1 - g2, db = b1 - b2;
        return ((512 + rMean) * dr * dr) + 1024 * dg * dg + ((767 - rMean) * db * db);
    }
}
