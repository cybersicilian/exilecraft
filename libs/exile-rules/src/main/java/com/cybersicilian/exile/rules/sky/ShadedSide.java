package com.cybersicilian.exile.rules.sky;

import com.cybersicilian.exile.rules.world.Geo;

/**
 * The side of a rock the sun never warms (#1785): toward the sky's pole, since the sun crosses the sky on the equator's
 * side. North of the equator that is toward the celestial north pole, south of it away from it ({@link Sky#pole}). Inside
 * the tropics the sun stands overhead for part of the year and the two sides differ less the nearer the equator, to
 * nothing on it; under the sky's still points the sun goes round on every side, and they differ as little.
 *
 * @param dir    the shaded side, a horizontal unit direction in world axes
 * @param weight 0 (the equator, a still point) to 1 (most places): how strongly the sides differ
 */
public record ShadedSide(Dir dir, double weight) {
    /** The shaded side at a map position in a globe's frame. */
    public static ShadedSide at(SkyCalibration c, Geo.Frame frame, double x, double z) {
        Geo.Position p = Geo.at(frame, x, 0, z);
        Dir pole = Sky.pole(c, p.latitude(), p.longitude());
        double level = Math.hypot(pole.x(), pole.z());
        if (level < 1e-9) return new ShadedSide(new Dir(0, 0, -1), 0);
        Dir dir = new Dir(pole.x() / level, 0, pole.z() / level);
        double open = c.axialTilt() <= 0 ? 1 : Math.min(1, level / Math.sin(Math.toRadians(c.axialTilt())));
        return new ShadedSide(p.latitude() < 0 ? dir.scale(-1) : dir, open * LocalSeason.swing(c, p.latitude()));
    }
}
