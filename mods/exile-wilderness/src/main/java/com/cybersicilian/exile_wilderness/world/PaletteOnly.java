package com.cybersicilian.exile_wilderness.world;

/**
 * Where a palette-only biome sits in the climate map (#1654, docs/biome-expansion.md § 3): a point no climate the
 * noise router produces can come near, with a distance penalty no real slot pays. The biome is then one of the biome
 * source's possible biomes, so feature order and structure checks cover it, but the climate map never returns it;
 * only the ring layer's slot sharing places it, on the ground of the biome its {@code like} row names.
 *
 * <p>A climate lookup returns the entry nearest the column's climate: the sum over the six parameters of the squared
 * distance to the entry's span, plus its offset squared, each in units of 1/10,000. The point stands {@link #FAR} out on
 * every axis, past all of {@link #REACH}, so even an entry whose offset were dropped by another mod's remapping would
 * sit farther off than the vanilla slots round it; and the offset alone outweighs the worst distance any real slot can
 * have from any climate in REACH.
 */
public final class PaletteOnly {
    /** Each of the point's six parameters: past every reachable climate, depth included (see REACH). */
    public static final float FAR = 5.0F;
    /** The point's offset: its squared distance alone exceeds any real slot's from any reachable climate. */
    public static final float OFFSET = 20.0F;

    /**
     * Generous bounds of the climate the overworld's noise router can produce, per parameter in the climate map's
     * order (temperature, humidity, continentalness, erosion, depth, weirdness): {low, high}. Depth is the widest, its
     * gradient over a tall world plus its offset.
     */
    static final float[][] REACH = {
            {-1.5F, 1.5F}, {-1.5F, 1.5F}, {-1.5F, 1.5F}, {-1.5F, 1.5F}, {-4.0F, 4.0F}, {-1.5F, 1.5F}
    };

    private PaletteOnly() {
    }

    /** A climate value in the climate map's fixed-point units, as Climate.quantizeCoord does. */
    static long quantize(float v) {
        return (long) (v * 10000.0F);
    }

    /** The worst squared distance a real slot inside REACH can have from a climate inside REACH: the box's diagonal. */
    static long worstRealDistance() {
        long sum = 0;
        for (float[] r : REACH) {
            long w = quantize(r[1]) - quantize(r[0]);
            sum += w * w;
        }
        return sum;
    }

    /** The nearest the palette point ever comes to a climate inside REACH, offset included. */
    static long nearestPaletteDistance() {
        long sum = quantize(OFFSET) * quantize(OFFSET);
        for (int i = 0; i < REACH.length; i++) {
            long gap = Math.max(0, quantize(FAR) - quantize(REACH[i][1]));
            sum += gap * gap;
        }
        return sum;
    }
}
