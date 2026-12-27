package com.cybersicilian.exile_wilderness.entity.nautilus;

/** Bounded three-dimensional pilot input, independent of entity networking and physics. */
public final class NautilusMotion {
    private NautilusMotion() {}

    public record Thrust(double x, double y, double z) {}

    /** Forward follows the pilot's view, including pitch; reverse goes the opposite way. */
    public static Thrust pilot(double yawDegrees, double pitchDegrees, double forward, double speed) {
        if (!Double.isFinite(yawDegrees) || !Double.isFinite(pitchDegrees)
                || !Double.isFinite(forward) || !Double.isFinite(speed) || speed <= 0) return new Thrust(0, 0, 0);
        double yaw = Math.toRadians(yawDegrees);
        double pitch = Math.toRadians(Math.max(-90, Math.min(90, pitchDegrees)));
        double power = Math.max(-1, Math.min(1, forward)) * speed;
        double horizontal = Math.cos(pitch) * power;
        return new Thrust(-Math.sin(yaw) * horizontal, -Math.sin(pitch) * power, Math.cos(yaw) * horizontal);
    }
}
