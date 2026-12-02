package com.cybersicilian.exile.rules.body;

/**
 * Where a place doses whoever stands in it (#1169): the {@code area} exposure trigger's predicate, past the biome and
 * dimension the caller matches first. It reads only properties of the spot (height, light, the air's pollution, the
 * sky, a roof overhead, water over the head and how far below the sea), so anything that changes them answers the
 * dose: dig below the band, light the cave, scrub the air, build a roof, or hold air around your head.
 *
 * <p>The Deep (#1170) is a depth band: from {@link #minDepth} blocks below sea level, every {@link #band} blocks
 * further down is one more band, and {@link #bands} says how many times over the place doses. Thin air (#1608) is the
 * same upward: with no {@code minDepth}, a {@code band} counts from {@link #minY}, one more band every {@code band}
 * blocks higher.
 *
 * @param minY         lowest block height (the feet) that is dosed, inclusive
 * @param maxY         highest, inclusive
 * @param minLight     darkest light level at the head that is dosed (0 to 15), inclusive
 * @param maxLight     brightest, inclusive
 * @param minPollution least pollution pressure (0 clean to 1 heavy) that doses; 0 doses clean air too
 * @param storm        only under the open sky while a storm is overhead
 * @param shelter      a solid block within this many blocks above the head stops the dose; 0 means no roof helps
 * @param minDepth     least depth below sea level (the feet) that is dosed, inclusive; {@link Integer#MIN_VALUE} for any
 * @param band         blocks per further band below {@code minDepth} (or, with no {@code minDepth}, above
 *                     {@code minY}); 0 means one band however deep or high
 * @param underwater   only while the head is under water (an air pocket, a sealed room or a diving bell keeps it off)
 */
public record Area(int minY, int maxY, int minLight, int maxLight, double minPollution, boolean storm, int shelter,
                   int minDepth, int band, boolean underwater) {
    /** {@link Here#roof} when nothing is overhead within the reach looked at. */
    public static final int NO_ROOF = Integer.MAX_VALUE;

    /** Every spot: no band, any light, any air, any sky, no shelter, any depth, wet or dry. */
    public static final Area ANYWHERE = new Area(Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 15, 0, false, 0);

    /** An area that asks nothing of depth or water. */
    public Area(int minY, int maxY, int minLight, int maxLight, double minPollution, boolean storm, int shelter) {
        this(minY, maxY, minLight, maxLight, minPollution, storm, shelter, Integer.MIN_VALUE, 0, false);
    }

    /**
     * What the trigger reads where a player stands. A caller need only read what the area asks for: the others are
     * not looked at.
     *
     * @param y          the feet's block height
     * @param light      light level at the head, 0 to 15
     * @param pollution  pollution pressure, 0 to 1
     * @param openSky    nothing but air between the head and the sky
     * @param storming   a storm is overhead
     * @param roof       blocks from the head up to the first solid block above it (1 is right overhead), or
     *                   {@link #NO_ROOF}
     * @param depth      blocks the feet are below sea level (negative above it)
     * @param underwater the head is in water
     */
    public record Here(int y, int light, double pollution, boolean openSky, boolean storming, int roof, int depth,
                       boolean underwater) {
        /** A spot on dry land at sea level. */
        public Here(int y, int light, double pollution, boolean openSky, boolean storming, int roof) {
            this(y, light, pollution, openSky, storming, roof, 0, false);
        }
    }

    /** Whether a roof within {@link #shelter} blocks keeps the dose off. */
    public boolean sheltered(Here h) {
        return shelter > 0 && h.roof() <= shelter;
    }

    /** Whether someone at {@code h} is dosed. */
    public boolean doses(Here h) {
        if (h.y() < minY || h.y() > maxY) return false;
        if (h.light() < minLight || h.light() > maxLight) return false;
        if (h.pollution() < minPollution) return false;
        if (storm && !(h.openSky() && h.storming())) return false;
        if (h.depth() < minDepth) return false;
        if (underwater && !h.underwater()) return false;
        return !sheltered(h);
    }

    /**
     * How many times over {@code h} is dosed: 0 when it isn't, 1 in the first band, one more each {@link #band} deeper
     * (or, for an altitude band, higher).
     */
    public int bands(Here h) {
        if (!doses(h)) return 0;
        return minDepth == Integer.MIN_VALUE ? altitudeBandAt(h.y()) : bandAt(h.depth());
    }

    /**
     * The altitude band at block height {@code y} (#1608, thin air): 1 from {@link #minY}, one more every {@link #band}
     * blocks higher. 1 for an area with no band or no floor, as any area that doses at all.
     */
    public int altitudeBandAt(int y) {
        if (band <= 0 || minY == Integer.MIN_VALUE || y < minY) return 1;
        return 1 + (y - minY) / band;
    }

    /**
     * The depth band at {@code depth} blocks below sea level by depth alone, whatever else the spot is (dry, lit, a
     * diving bell): what a sounding reads (#1299). 0 above {@link #minDepth} or for an area with no depth band.
     */
    public int bandAt(int depth) {
        if (minDepth == Integer.MIN_VALUE || depth < minDepth) return 0;
        return band <= 0 ? 1 : 1 + (depth - minDepth) / band;
    }

    /**
     * Breath (air ticks) squeezed out each second at {@code bands} bands, {@code perBand} a band, cut as vanilla's
     * Respiration cuts drowning: an oxygen bonus of {@code n} keeps {@code n} breaths in {@code n + 1}.
     */
    public static int breathDrain(int perBand, int bands, double oxygenBonus) {
        if (perBand <= 0 || bands <= 0) return 0;
        return (int) Math.round(perBand * bands / (1 + Math.max(0, oxygenBonus)));
    }
}
