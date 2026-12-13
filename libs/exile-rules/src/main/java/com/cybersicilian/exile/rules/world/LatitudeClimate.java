package com.cybersicilian.exile.rules.world;

/**
 * Climate by latitude on the globe (#3372): both poles cold, the equator hot, temperate bands between. The overworld
 * is a sphere drawn as a disc with the north pole at its centre (docs/globe.md), so a column {@code r} blocks out
 * stands at latitude 90 degrees less its arc. The climate map's temperature there becomes a blend of its own noise
 * and the latitude's {@link #target}; wetness is untouched.
 *
 * <p>Temperatures are the climate map's own units (-1 frozen .. 1 hot; vanilla reads frozen below -0.45, cold to
 * -0.15, temperate to 0.2, warm to 0.55, hot above).
 *
 * @param weight   how much of the temperature is the latitude's, 0 (the map's noise alone) to 1; the rest is noise,
 *                 which keeps a band's edge ragged
 * @param equator  the temperature the latitude asks for on the equator
 * @param pole     the temperature it asks for at either pole
 * @param homeRadius within this many blocks of the north pole (the landing's home ground) latitude counts for nothing
 * @param homeFade over this many blocks past {@code homeRadius} it comes in, smoothly
 */
public record LatitudeClimate(double weight, double equator, double pole, double homeRadius, double homeFade) {
    public LatitudeClimate {
        if (!(weight >= 0 && weight <= 1)) throw new IllegalArgumentException("weight is a share, 0 to 1");
        if (homeRadius < 0 || homeFade < 0) throw new IllegalArgumentException("the home ground has no negative size");
    }

    /** Degrees north (+) or south (-) of a column {@code r} blocks from the north pole on a sphere of {@code sphereRadius}. */
    public static double latitude(double r, double sphereRadius) {
        if (sphereRadius <= 0) return 90;
        return Math.max(-90, 90 - Math.toDegrees(Math.max(0, r) / sphereRadius));
    }

    /** The temperature a latitude asks for: {@link #pole} at 90 north or south, {@link #equator} at 0, by the sun's cosine. */
    public double target(double latitudeDegrees) {
        double sun = Math.cos(Math.toRadians(Math.max(-90, Math.min(90, latitudeDegrees))));
        return pole + (equator - pole) * sun;
    }

    /** The latitude's share of the temperature {@code r} blocks out: nothing on the home ground, {@link #weight} past its fade. */
    public double share(double r) {
        if (r <= homeRadius) return 0;
        if (homeFade <= 0 || r >= homeRadius + homeFade) return weight;
        double t = (r - homeRadius) / homeFade;
        return weight * t * t * (3 - 2 * t);
    }

    /** The column's temperature: the map's {@code noise} blended toward its latitude's target, kept within -1 .. 1. */
    public double temperature(double noise, double r, double sphereRadius) {
        double s = share(r);
        if (s <= 0 || sphereRadius <= 0) return noise;
        double t = noise * (1 - s) + target(latitude(r, sphereRadius)) * s;
        return Math.max(-1, Math.min(1, t));
    }
}
