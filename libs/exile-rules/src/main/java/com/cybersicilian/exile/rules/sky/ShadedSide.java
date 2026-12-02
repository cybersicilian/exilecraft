package com.cybersicilian.exile.rules.sky;

import com.cybersicilian.exile.rules.world.Geo;

/**
 * The side of a rock the sun never warms (#1785): toward the nearer pole, since the sun crosses the sky on the equator's
 * side. North of the equator that is toward the Foundry, south of it toward the rim. Inside the tropics the sun stands
 * overhead for part of the year and the two sides differ less the nearer the equator, to nothing on it.
 *
 * @param dir    the shaded side, a horizontal unit direction in world axes
 * @param weight 0 (the equator) to 1 (from the tropics to the poles): how strongly the sides differ
 */
public record ShadedSide(Dir dir, double weight) {
    /** The shaded side at a map position in a globe's frame. */
    public static ShadedSide at(SkyCalibration c, Geo.Frame frame, double x, double z) {
        double latitude = Geo.at(frame, x, 0, z).latitude();
        // Toward the origin (the Foundry) is true north out to the rim; past the rim the map turns over the south pole.
        double r = Math.hypot(x, z);
        Dir north = new Dir(-x, 0, -z).horizontal();
        boolean south = latitude < 0;
        boolean past = r > frame.pole();
        return new ShadedSide(south != past ? north.scale(-1) : north, LocalSeason.swing(c, latitude));
    }
}
