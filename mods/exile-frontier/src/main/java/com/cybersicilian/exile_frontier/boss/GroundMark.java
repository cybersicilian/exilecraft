package com.cybersicilian.exile_frontier.boss;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Where a wound-up blow will land, marked on the ground for everyone while it winds up: the edge of what it hits, and
 * a second ring filling out from the spot that meets the edge as the blow lands, so a player reads both where to step
 * and how long they have. Server particles, so it shows whether or not the boss is on a player's screen, each on the
 * ground under it ({@link GroundTell#surface}).
 *
 * @param at the spot, on the ground
 * @param radius how far from the spot the blow hits, in blocks
 * @param particle what the rings are drawn in
 */
public record GroundMark(Vec3 at, double radius, ParticleOptions particle) implements GroundTell {
    /** Blocks between the edge's points. */
    private static final double SPACING = 0.8;

    /** Draws the mark {@code progress} (0 to 1) of the way through its wind-up. */
    @Override
    public void draw(ServerLevel level, double progress) {
        ring(level, radius, 0.0);
        if (progress > 0.05) {
            ring(level, radius * Math.min(1.0, progress), progress * Math.PI); // it turns as it fills
        }
    }

    private void ring(ServerLevel level, double r, double turn) {
        int points = Math.max(6, (int) (r * Math.PI * 2.0 / SPACING));
        for (int i = 0; i < points; i++) {
            double a = turn + i * Math.PI * 2.0 / points;
            double x = at.x + Math.cos(a) * r;
            double z = at.z + Math.sin(a) * r;
            level.sendParticles(particle, x, GroundTell.surface(level, x, at.y, z) + 0.1, z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }
}
