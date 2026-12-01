package com.cybersicilian.exile_legends.raids;

/**
 * Biters played for horror (Ian, 2026-11-30): the rules behind the dread, with no Minecraft types. A pack of biters
 * near thickens the fog round the player and is heard chittering before it is seen ({@code DreadClient}); in the
 * biter dimension the hive hears a player who lingers, and its Queens and Overminds come hunting ({@link DreadHunt}).
 */
public final class Dread {
    /** Biters within this many blocks thicken the fog. */
    public static final double FOG_REACH = 48;
    /** Fewer than this many near: a stray, no fog. */
    public static final int PACK = 3;
    /** This many near: the fog at its thickest. */
    public static final int SWARM = 9;
    /** Where the fog is solid at its thickest, in blocks. */
    public static final float CLOSEST = 18F;
    /** Chittering is heard from a pack this far off, and no further. */
    public static final double HEARD = 96;
    /** Nearer than this, the biters are in sight: no more chittering ahead of them. */
    public static final double SEEN = 20;
    /** The fog eases toward its target by this much a tick (about two seconds from clear to thickest). */
    public static final double EASE = 0.025;

    /** In the biter dimension, the hive takes this long to notice a newcomer. */
    public static final int GRACE_SECONDS = 120;
    /** Then its hunters hear a player this far off, in blocks... */
    public static final double HUNT_NEAR = 48;
    /** ...a few blocks more for every minute after the grace... */
    public static final double HUNT_PER_MINUTE = 8;
    /** ...up to this. */
    public static final double HUNT_FAR = 160;

    private Dread() {
    }

    /** The fog's strength, 0 (none) to 1 (thickest), with {@code near} biters within {@link #FOG_REACH}. */
    public static double fog(int near) {
        if (near < PACK) return 0;
        return Math.min(1, (near - PACK + 1) / (double) (SWARM - PACK + 1));
    }

    /** Where the fog is solid at this strength, from the normal {@code far} plane in toward {@link #CLOSEST}. */
    public static float farPlane(float far, double strength) {
        if (strength <= 0 || far <= CLOSEST) return far;
        return (float) (far + (CLOSEST - far) * Math.min(1, strength));
    }

    /** One tick of easing from {@code current} toward {@code target}, at most {@link #EASE}. */
    public static double ease(double current, double target) {
        double d = target - current;
        return Math.abs(d) <= EASE ? target : current + Math.signum(d) * EASE;
    }

    /** Whether the nearest biter is heard but not yet seen (the pack's chittering, ahead of it). */
    public static boolean chitters(double nearest) {
        return nearest >= SEEN && nearest <= HEARD;
    }

    /**
     * How far the biter dimension's hunters hear a player who has been there {@code seconds}: nothing in the grace,
     * then {@link #HUNT_NEAR} growing by {@link #HUNT_PER_MINUTE} a minute to {@link #HUNT_FAR}. A player crouching
     * moves quietly and is heard at half that: the verb that keeps a long expedition alive.
     */
    public static double huntRange(long seconds, boolean sneaking) {
        if (seconds < GRACE_SECONDS) return 0;
        double r = Math.min(HUNT_FAR, HUNT_NEAR + (seconds - GRACE_SECONDS) / 60.0 * HUNT_PER_MINUTE);
        return sneaking ? r / 2 : r;
    }
}
