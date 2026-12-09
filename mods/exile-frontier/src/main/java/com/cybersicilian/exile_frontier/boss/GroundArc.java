package com.cybersicilian.exile_frontier.boss;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Where a wound-up sweep will pass, marked on the ground for everyone while it winds up: a band of arc round the boss
 * (its inner and outer edges) and two bars that start at the arc's ends and close on its middle as the blow lands, the
 * way a pair of jaws claps shut. A player reads both where is safe (inside the inner edge, past the outer one, or behind
 * the arc) and how long they have. Server particles, each on the ground under it near {@code centre}'s height.
 *
 * @param centre where the sweep turns about, on the ground (the boss's feet)
 * @param yaw the facing the arc is centred on, in degrees (Minecraft's yRot)
 * @param inner the band's inner radius, in blocks: nearer than this is under the sweep
 * @param outer the band's outer radius, in blocks
 * @param halfAngle half the arc's width, in degrees either side of {@code yaw}
 * @param particle what the band is drawn in
 */
public record GroundArc(Vec3 centre, float yaw, double inner, double outer, double halfAngle,
        ParticleOptions particle) implements GroundTell {
    /** Blocks between the edges' points. */
    private static final double SPACING = 0.8;

    @Override
    public void draw(ServerLevel level, double progress) {
        double half = Math.toRadians(halfAngle);
        for (double r : new double[] {inner, outer}) {
            int n = Math.max(2, (int) Math.ceil(2.0 * half * r / SPACING));
            for (int i = 0; i <= n; i++) {
                point(level, -half + 2.0 * half * i / n, r);
            }
        }
        double closing = half * (1.0 - Math.min(1.0, progress));
        for (double r = inner; r <= outer + 1.0E-6; r += 0.5) {
            point(level, closing, r);
            point(level, -closing, r);
        }
    }

    /** Whether {@code at} stands in the band, whatever its height. */
    public boolean contains(Vec3 at) {
        double dx = at.x - centre.x;
        double dz = at.z - centre.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < inner || distance > outer) return false;
        Vec3 ahead = Vec3.directionFromRotation(0.0F, yaw);
        return (dx * ahead.x + dz * ahead.z) / distance >= Math.cos(Math.toRadians(halfAngle));
    }

    private void point(ServerLevel level, double angle, double radius) {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, yaw);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double x = (ahead.x * cos - ahead.z * sin) * radius;
        double z = (ahead.x * sin + ahead.z * cos) * radius;
        double y = GroundTell.surface(level, centre.x + x, centre.y, centre.z + z) + 0.1;
        level.sendParticles(particle, centre.x + x, y, centre.z + z, 1, 0.0, 0.0, 0.0, 0.0);
    }
}
