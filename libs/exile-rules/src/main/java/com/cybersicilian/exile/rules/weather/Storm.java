package com.cybersicilian.exile.rules.weather;

/**
 * One weather system as the pack's rules see it, whatever engine made it (Weather, Storms & Tornadoes in the pack,
 * vanilla's world-wide rain without it). A snapshot: where it is, how big, which way it moves, and how bad it is.
 *
 * @param id            the engine's id for it, stable while it lives (a warning is given once per id)
 * @param kind          what it is
 * @param fScale        a funnel's strength, 0 to 5 (F0 to F5; a cyclone's C0 to C5); -1 when there is no funnel
 * @param x             centre, block x
 * @param z             centre, block z
 * @param radius        blocks from the centre that it covers
 * @param vx            blocks per tick it moves along x
 * @param vz            blocks per tick it moves along z
 * @param precipitating rain, snow or hail is falling under it
 * @param intensity     0 to 1, how hard it is blowing or falling now (a sandstorm's or snowstorm's thickness)
 */
public record Storm(long id, Kind kind, int fScale, double x, double z, double radius, double vx, double vz,
        boolean precipitating, double intensity) {

    /** What a weather system is, mildest first; {@link #severity()} orders warnings. */
    public enum Kind {
        RAIN, HIGH_WIND, THUNDER, HAIL, SANDSTORM, SNOWSTORM, TORNADO, CYCLONE;

        /** A funnel: a tornado over land or a cyclone over water. */
        public boolean funnel() { return this == TORNADO || this == CYCLONE; }

        /** A thick, ground-level storm of blown particles: a whiteout. */
        public boolean whiteout() { return this == SANDSTORM || this == SNOWSTORM; }

        /** Heavy rain: what fills rivers. Plain rain and dry storms don't. */
        public boolean soaks() { return this == THUNDER || this == HAIL || funnel(); }
    }

    /** How bad it is, for choosing which warning to give: the kind's rank, then a funnel's scale. */
    public int severity() { return kind.ordinal() * 10 + Math.max(0, fScale); }

    /** Whether the block column at (px, pz) is under it. */
    public boolean covers(double px, double pz) {
        double dx = px - x, dz = pz - z;
        return dx * dx + dz * dz <= radius * radius;
    }

    /** Whether it pours heavily enough to raise water: heavy rain falling. */
    public boolean soaking() { return precipitating && kind.soaks(); }
}
