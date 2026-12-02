package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.geo.Seeded;

/**
 * How thick counted things stand on the ball (docs/globe.md § Generated on the sphere, rule 4; #1617). A map block r
 * out stands for {@link GlobeMap#areaScale} blocks of ball, so whatever is counted per map area (structures on a
 * spacing grid, rare features, wayside finds) comes out 1/k too thick along the rim: 9 times at 9,000 out. Keeping
 * each candidate with probability k evens it out per area of ball; spreading a fixed count by ball area does the same
 * for guaranteed copies. Per-block decoration the player walks among (trees, ores, boulders, grass) is not thinned.
 *
 * <p>Pure: a sphere radius of 0 (or less) is flat ground, where every candidate stays and areas are map areas. The
 * Python mirror is tools/worldgen/structure_spread.py.
 */
public final class GlobeDensity {
    /** Mixed into the keep hash, so the keep never lines up with the draw that put the candidate there. */
    private static final int KEEP = 0x610BE5;

    private GlobeDensity() {
    }

    /** The share of candidates kept at (x, z) on a sphere of this radius: areaScale there, 1 on flat ground. */
    public static double keepChance(double x, double z, double sphereRadius) {
        return sphereRadius > 0 ? GlobeMap.areaScale(Math.hypot(x, z), sphereRadius) : 1;
    }

    /**
     * Whether the candidate in chunk (cx, cz) stays: a pure function of the seed, the set's salt and the chunk, kept
     * with probability {@link #keepChance} at the chunk's middle.
     */
    public static boolean keep(long seed, int salt, int cx, int cz, double sphereRadius) {
        double chance = keepChance(cx * 16.0 + 8, cz * 16.0 + 8, sphereRadius);
        return chance >= 1 || Seeded.unit(Seeded.mix(Seeded.hash(seed, cx, cz, salt), KEEP)) < chance;
    }

    /** The ground between two circles round the centre: on the ball on a sphere's map, else the map's annulus. */
    public static double annulusArea(double inner, double outer, double sphereRadius) {
        if (sphereRadius <= 0) {
            return Math.PI * Math.max(0, outer * outer - inner * inner);
        }
        return 2 * Math.PI * sphereRadius * sphereRadius
                * Math.max(0, Math.cos(inner / sphereRadius) - Math.cos(outer / sphereRadius));
    }

    /**
     * The circle enclosing {@code share} (0 to 1) of the ground between two circles round the centre, counted on the
     * ball on a sphere's map: a sunflower spread laid out at these radii stands evenly on the ground.
     */
    public static double equalAreaRadius(double inner, double outer, double share, double sphereRadius) {
        if (sphereRadius <= 0) {
            return Math.sqrt(inner * inner + share * (outer * outer - inner * inner));
        }
        double a = Math.cos(inner / sphereRadius);
        double b = Math.cos(Math.min(outer, Math.PI * sphereRadius) / sphereRadius);
        return sphereRadius * Math.acos(Math.max(-1, Math.min(1, a - share * (a - b))));
    }
}
