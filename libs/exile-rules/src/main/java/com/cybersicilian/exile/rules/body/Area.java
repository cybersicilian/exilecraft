package com.cybersicilian.exile.rules.body;

/**
 * Where a place doses whoever stands in it (#1169): the {@code area} exposure trigger's predicate, past the biome and
 * dimension the caller matches first. It reads only properties of the spot (height, light, the air's pollution, the
 * sky, a roof overhead), so anything that changes them answers the dose: dig below the band, light the cave, scrub
 * the air, or build a roof.
 *
 * @param minY         lowest block height (the feet) that is dosed, inclusive
 * @param maxY         highest, inclusive
 * @param minLight     darkest light level at the head that is dosed (0 to 15), inclusive
 * @param maxLight     brightest, inclusive
 * @param minPollution least pollution pressure (0 clean to 1 heavy) that doses; 0 doses clean air too
 * @param storm        only under the open sky while a storm is overhead
 * @param shelter      a solid block within this many blocks above the head stops the dose; 0 means no roof helps
 */
public record Area(int minY, int maxY, int minLight, int maxLight, double minPollution, boolean storm, int shelter) {
    /** {@link Here#roof} when nothing is overhead within the reach looked at. */
    public static final int NO_ROOF = Integer.MAX_VALUE;

    /** Every spot: no band, any light, any air, any sky, no shelter. */
    public static final Area ANYWHERE = new Area(Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 15, 0, false, 0);

    /**
     * What the trigger reads where a player stands. A caller need only read what the area asks for: the others are
     * not looked at.
     *
     * @param y         the feet's block height
     * @param light     light level at the head, 0 to 15
     * @param pollution pollution pressure, 0 to 1
     * @param openSky   nothing but air between the head and the sky
     * @param storming  a storm is overhead
     * @param roof      blocks from the head up to the first solid block above it (1 is right overhead), or
     *                  {@link #NO_ROOF}
     */
    public record Here(int y, int light, double pollution, boolean openSky, boolean storming, int roof) {}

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
        return !sheltered(h);
    }
}
