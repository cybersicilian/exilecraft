package com.cybersicilian.exile_frontier.boss;

import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * A path something will run, lit faintly while it winds up, with the place it ends flaring brighter as the run comes:
 * the Splinter Matriarch's shatter-run (docs/bosses/03-splinter-matriarch.md § Phase two). The path is any polyline
 * (along a strand, up a wall, over the floor), not only the ground, so a player reads the whole lane before it fills.
 *
 * @param path the points the run passes through, in order
 * @param dust what the path is drawn in, a point every {@link #SPACING} blocks
 * @param flare what the end flares in
 */
public record GroundPath(List<Vec3> path, ParticleOptions dust, ParticleOptions flare) implements GroundTell {
    private static final double SPACING = 1.0;

    @Override
    public void draw(ServerLevel level, double progress) {
        for (int i = 1; i < path.size(); i++) {
            Vec3 a = path.get(i - 1), b = path.get(i);
            double length = a.distanceTo(b);
            for (double d = 0; d < length; d += SPACING) {
                Vec3 p = a.lerp(b, d / length);
                level.sendParticles(dust, p.x, p.y + 0.1, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        Vec3 end = path.get(path.size() - 1);
        int count = 2 + (int) (progress * 8);
        level.sendParticles(flare, end.x, end.y + 0.3, end.z, count, 0.3, 0.3, 0.3, 0.02);
    }

    /** The path's whole length, in blocks. */
    public double length() {
        double total = 0;
        for (int i = 1; i < path.size(); i++) total += path.get(i - 1).distanceTo(path.get(i));
        return total;
    }

    /** The point {@code s} blocks along it (clamped to its ends). */
    public Vec3 at(double s) {
        for (int i = 1; i < path.size(); i++) {
            Vec3 a = path.get(i - 1), b = path.get(i);
            double length = a.distanceTo(b);
            if (s <= length) return length <= 0 ? b : a.lerp(b, Math.max(0.0, s) / length);
            s -= length;
        }
        return path.get(path.size() - 1);
    }
}
