package com.cybersicilian.exile_frontier.boss.matriarch;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A scripted jump from one spot to another, ticked along its curve so it lands exactly on the spot its tell marked
 * (vanilla's ballistics drift with drag and friction). A hop arcs over the higher end; a drop (off a ceiling) falls,
 * gathering speed, with no rise.
 *
 * @param from where her feet set off
 * @param to where her feet will land
 * @param ticks how long it takes
 * @param rise how far the arc climbs over the higher end, blocks (0 for a drop)
 */
public record Leap(Vec3 from, Vec3 to, int ticks, double rise) {
    /** A hop: its height and time by its length. */
    public static Leap hop(Vec3 from, Vec3 to) {
        double length = from.distanceTo(to);
        return new Leap(from, to, Mth.clamp((int) Math.round(6 + length * 0.7), 10, 20), Math.max(1.2, length * 0.22));
    }

    /** A drop off a ceiling: no rise, a fall that gathers speed. */
    public static Leap drop(Vec3 from, Vec3 to) {
        return new Leap(from, to, Mth.clamp((int) Math.round(5 + Math.sqrt(Math.max(0.0, from.y - to.y)) * 3), 8, 18), 0.0);
    }

    /** Where her feet are {@code t} ticks into it. */
    public Vec3 at(double t) {
        double u = Mth.clamp(t / ticks, 0.0, 1.0);
        double x = Mth.lerp(u, from.x, to.x);
        double z = Mth.lerp(u, from.z, to.z);
        double y = rise <= 0
                ? from.y + (to.y - from.y) * u * u
                : Mth.lerp(u, from.y, to.y) + (Math.max(from.y, to.y) - Mth.lerp(u, from.y, to.y) + rise) * 4.0 * u * (1.0 - u);
        return new Vec3(x, y, z);
    }
}
