package com.cybersicilian.exile_command.logic;

/**
 * The bird's-eye camera's geometry in plain numbers, so it can be tested without a client: where the camera sits to
 * look at a point on the ground from a height, and how panning moves that point. Angles are Minecraft's: yaw 0 faces
 * +z (south) and turns towards -x (west), pitch 90 looks straight down.
 */
public final class BirdsEye {
    public static final double MIN_LIFT = 8, MAX_LIFT = 96, START_LIFT = 32, START_AHEAD = 20;
    public static final float MIN_PITCH = 35F, MAX_PITCH = 89F, START_PITCH = 60F;

    private BirdsEye() {
    }

    /** The unit look direction {x, y, z} for a yaw and pitch in degrees. */
    public static double[] look(float yaw, float pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new double[] {-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
    }

    /** Where the camera sits to look at ground point (x, y, z) along yaw and pitch from {@code lift} blocks above it. */
    public static double[] camera(double x, double y, double z, float yaw, float pitch, double lift) {
        double[] d = look(yaw, pitch);
        double dist = lift / Math.max(0.05, Math.sin(Math.toRadians(pitch)));
        return new double[] {x - d[0] * dist, y - d[1] * dist, z - d[2] * dist};
    }

    /**
     * The focus (fx, fz) moved {@code right} and {@code forward} blocks as seen facing {@code yaw}, then pulled back
     * within {@code radius} of (cx, cz): the camera never looks past what the post could see.
     */
    public static double[] pan(double fx, double fz, float yaw, double right, double forward, double cx, double cz, double radius) {
        double y = Math.toRadians(yaw);
        double fwdX = -Math.sin(y), fwdZ = Math.cos(y);
        double x = fx + fwdX * forward - fwdZ * right, z = fz + fwdZ * forward + fwdX * right;
        double dx = x - cx, dz = z - cz, d = Math.sqrt(dx * dx + dz * dz);
        if (d > radius && d > 0) {
            x = cx + dx / d * radius;
            z = cz + dz / d * radius;
        }
        return new double[] {x, z};
    }

    public static double clampLift(double lift) {
        return Math.max(MIN_LIFT, Math.min(MAX_LIFT, lift));
    }

    public static float clampPitch(float pitch) {
        return Math.max(MIN_PITCH, Math.min(MAX_PITCH, pitch));
    }
}
