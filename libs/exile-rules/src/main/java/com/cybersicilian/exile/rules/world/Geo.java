package com.cybersicilian.exile.rules.world;

import java.util.Locale;

/**
 * Where a point stands on the globe, as a player reads it: latitude, longitude and altitude (docs/globe.md
 * § Coordinates). Block coordinates stay the game's own; this is only how they are shown.
 *
 * <p>A layer's disc is its sphere's azimuthal-equidistant map round the Foundry, the north pole, so latitude falls
 * evenly with distance out from the centre: 90° N at the Foundry, 0° at half the pole distance, 90° S at the rim
 * (the south pole, {@link Frame#pole} out). Longitude is the angle round the pole, east positive: 0° on the meridian
 * running due south (+z) of the Foundry, where the map's compass and the globe's agree (north toward the Foundry,
 * east toward +x), and 180° on the one running due north (-z). Altitude is height above the frame's datum (its sea
 * level), in metres (blocks). Every layer that maps the same sphere at a scale gets the same latitude and longitude
 * for the point under the same spot, so a pole distance is all a frame needs.
 */
public final class Geo {
    /** Closer to the centre than this, a point is the pole itself and has no longitude. */
    static final double POLE = 1e-9;

    private Geo() {
    }

    /**
     * A layer's frame: how far its south pole (the rim) lies from the Foundry on its map, and the y that reads as
     * altitude 0.
     */
    public record Frame(double pole, int datum) {
        public Frame {
            if (!(pole > 0) || Double.isInfinite(pole)) {
                throw new IllegalArgumentException("a frame's pole distance must be positive: " + pole);
            }
        }

        /** The same sphere seen from a layer whose map is {@code scale} times this one's, with its own datum. */
        public Frame scaled(double scale, int datum) {
            return new Frame(pole * scale, datum);
        }
    }

    /** Degrees north (+) or south (-), degrees east (+) or west (-), and metres above the datum. */
    public record Position(double latitude, double longitude, double altitude) {
    }

    /** The latitude, longitude and altitude a map position stands for in a frame. */
    public static Position at(Frame frame, double x, double y, double z) {
        double pole = frame.pole();
        double r = Math.hypot(x, z);
        double lon = r < POLE ? 0 : Math.toDegrees(Math.atan2(x, z));
        if (r > pole) {
            // The margin past the rim: over the south pole, the point that far short of it on the opposite bearing.
            r = Math.max(0, 2 * pole - r);
            lon += lon > 0 ? -180 : 180;
        }
        if (lon <= -180) {
            lon += 360;
        }
        return new Position(90 - 180 * r / pole, lon, y - frame.datum());
    }

    /** {@code 12.35° N}: N above the equator, S below, no letter on it. */
    public static String latitude(double degrees, int decimals) {
        long units = units(degrees, decimals);
        return degrees(units, decimals) + (units == 0 ? "" : degrees > 0 ? " N" : " S");
    }

    /** {@code 45.68° E}: E east of the prime meridian, W west, no letter on it or on its antimeridian. */
    public static String longitude(double degrees, int decimals) {
        long units = units(degrees, decimals);
        boolean meridian = units == 0 || units == 180 * scale(decimals);
        return degrees(units, decimals) + (meridian ? "" : degrees > 0 ? " E" : " W");
    }

    /** {@code 42 m}, {@code -12.5 m}: metres above (or below) the datum, never {@code -0}. */
    public static String altitude(double metres, int decimals) {
        long units = units(metres, decimals);
        String text = String.format(Locale.ROOT, "%." + decimals + "f", units / (double) scale(decimals));
        return (units != 0 && metres < 0 ? "-" : "") + text + " m";
    }

    /** {@code 12.35° N, 45.68° E, 42 m}. */
    public static String text(Position p, int decimals, int altitudeDecimals) {
        return latitude(p.latitude(), decimals) + ", " + longitude(p.longitude(), decimals) + ", "
                + altitude(p.altitude(), altitudeDecimals);
    }

    private static long units(double value, int decimals) {
        return Math.round(Math.abs(value) * scale(decimals));
    }

    private static long scale(int decimals) {
        if (decimals < 0 || decimals > 9) {
            throw new IllegalArgumentException("decimals out of range: " + decimals);
        }
        long scale = 1;
        for (int i = 0; i < decimals; i++) {
            scale *= 10;
        }
        return scale;
    }

    private static String degrees(long units, int decimals) {
        return String.format(Locale.ROOT, "%." + decimals + "f", units / (double) scale(decimals)) + "°";
    }
}
