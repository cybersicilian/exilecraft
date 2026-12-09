package com.cybersicilian.exile_frontier.boss;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Where a wound-up thrust will run, marked on the ground for everyone while it winds up: the lane's two edges from
 * {@code from} to {@code to}, and a bar across it that runs from the boss and meets the far end as the blow lands, so
 * a player reads both which way to step and how long they have. Server particles, each on the ground under it near
 * {@code from}'s height.
 *
 * @param from where the thrust starts, on the ground
 * @param to where it stops (short of a wall it would hit)
 * @param halfWidth how far either side of the line it hits, in blocks
 * @param particle what the lane is drawn in
 */
public record GroundLane(Vec3 from, Vec3 to, double halfWidth, ParticleOptions particle) implements GroundTell {
    /** Blocks between the edges' points. */
    private static final double SPACING = 0.8;

    @Override
    public void draw(ServerLevel level, double progress) {
        Vec3 run = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        double length = run.length();
        if (length < 1.0E-3) return;
        Vec3 along = run.scale(1.0 / length);
        Vec3 side = new Vec3(-along.z, 0.0, along.x).scale(halfWidth);
        for (double d = 0.0; d <= length; d += SPACING) {
            point(level, along.scale(d).add(side));
            point(level, along.scale(d).subtract(side));
        }
        Vec3 bar = along.scale(length * Math.min(1.0, progress));
        for (double s = -1.0; s <= 1.0; s += 0.5) {
            point(level, bar.add(side.scale(s)));
        }
    }

    private void point(ServerLevel level, Vec3 offset) {
        double x = from.x + offset.x, z = from.z + offset.z;
        level.sendParticles(particle, x, GroundTell.surface(level, x, from.y, z) + 0.1, z, 1, 0.0, 0.0, 0.0, 0.0);
    }
}
