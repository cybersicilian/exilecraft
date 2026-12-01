package com.cybersicilian.exile_wilderness.world.globe;

/**
 * The geometry of a layer's disc read as a sphere map (docs/globe.md): an azimuthal-equidistant map with the north
 * pole at the centre, so a point's distance from the centre is its true distance from the pole and the rim is the
 * south pole. Pure: no Minecraft classes, so it can move to the rules library unchanged.
 */
public final class GlobeMap {
    /** Closer to the centre than this, a point is the pole itself. */
    static final double POLE = 0.5;

    private GlobeMap() {
    }

    /**
     * The point on the far side of the sphere: {@code radius - r} out on the opposite bearing. Its own inverse
     * everywhere but the poles. The north pole (the centre) goes to the south pole, which is the whole rim; this
     * picks the point due south (+z), where the Rising stands.
     */
    public static double[] antipode(double x, double z, double radius) {
        double r = Math.hypot(x, z);
        if (r < POLE) {
            return new double[] {0, radius};
        }
        double k = (radius - r) / r;
        return new double[] {-x * k, -z * k};
    }

    /**
     * The yaw after the half turn about the east-west axis that a crossing through the centre makes: going down and
     * coming up turns a player over, so north and south swap and east and west stay (the turn
     * {@code SeeThroughPortals.Turn.FLIP} describes). A rotation, never a mirror.
     */
    public static float flipYaw(float yaw) {
        return 180f - yaw;
    }
}
