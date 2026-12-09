package com.cybersicilian.exile_frontier.boss;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * A boss's scripted jump from one spot to another, ticked along its curve so it lands exactly on the spot its tell
 * marked (vanilla's ballistics drift with drag and friction). A hop arcs over the higher end; a drop (off a ceiling)
 * falls, gathering speed, with no rise. The Splinter Matriarch's pounce and drop and the Slag Regent's jump smash
 * ({@link RegentLeap}) fly on it: {@link #carry} each tick in the air, {@link #release} once down (or killed, or loaded
 * mid-leap, since the arc is not saved).
 *
 * @param from where its feet set off
 * @param to where its feet will land
 * @param ticks how long it takes
 * @param rise how far the arc climbs over the higher end, blocks (0 for a drop)
 */
public record Leap(Vec3 from, Vec3 to, int ticks, double rise) {
    /**
     * Puts {@code body} where the arc has it {@code tick} ticks in, out of the world's physics so nothing turns it off
     * the curve, and sends the move to clients that tick so they draw the arc, not a step every few ticks.
     */
    public void carry(Entity body, int tick) {
        body.noPhysics = true;
        body.setNoGravity(true);
        body.setDeltaMovement(Vec3.ZERO);
        Vec3 at = at(tick);
        body.setPos(at.x, at.y, at.z);
        body.hasImpulse = true;
    }

    /** Back under the world's physics and gravity. */
    public static void release(Entity body) {
        body.noPhysics = false;
        body.setNoGravity(false);
    }

    /** A hop: its height and time by its length. */
    public static Leap hop(Vec3 from, Vec3 to) {
        double length = from.distanceTo(to);
        return new Leap(from, to, Mth.clamp((int) Math.round(6 + length * 0.7), 10, 20), Math.max(1.2, length * 0.22));
    }

    /** A drop off a ceiling: no rise, a fall that gathers speed. */
    public static Leap drop(Vec3 from, Vec3 to) {
        return new Leap(from, to, Mth.clamp((int) Math.round(5 + Math.sqrt(Math.max(0.0, from.y - to.y)) * 3), 8, 18), 0.0);
    }

    /** Where its feet are {@code t} ticks into it. */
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
