package com.cybersicilian.exile.rules.motion;

/**
 * How a walking creature turns and gathers pace (#2722, docs/natural-movement.md). Vanilla swings a mob's heading up to
 * 90 degrees a tick and gives it full speed at once, whichever way it faces, so it pivots on the spot and lurches. Here
 * a body turns at a rate its size sets, slows into a turn by how far it faces from where it is going, gathers and
 * sheds pace over a few ticks, and eases to a stop as it arrives. A chasing creature turns twice as fast and keeps
 * more of its pace through a turn, so a fight stays as quick as vanilla's.
 *
 * <p>Pure: no Minecraft classes. Angles in degrees, widths and distances in blocks, pace as a share of full speed.
 */
public final class Gait {
    /** A body turns {@code TURN / (BODY + width)} degrees a tick: a rat 36, a cow 24, a horse 18, a ravager 14. */
    static final double TURN = 36.0, BODY = 0.6;
    /** Slowest turn, for the biggest bodies; vanilla's 90 caps a chaser. */
    static final float MIN_TURN = 8, MAX_TURN = 90;
    /** Pace kept facing well away from the way: enough to creep round, not to slide sideways. */
    static final double CREEP = 0.15, CHASE_CREEP = 0.6;
    /** Pace gained and shed in a tick, as a share of full speed. */
    static final double GAIN = 0.2, SHED = 0.34;
    /** Within this many blocks of the end of its path a creature eases down, to no less than {@link #LAST_STEP}. */
    static final double ARRIVE = 1.5, LAST_STEP = 0.35;

    private Gait() {}

    /** Degrees a body {@code width} blocks wide turns in a tick. */
    public static float turnRate(double width, boolean chasing) {
        double rate = TURN / (BODY + Math.max(0, width));
        if (chasing) rate *= 2;
        return (float) Math.max(MIN_TURN, Math.min(MAX_TURN, rate));
    }

    /** The pace kept facing {@code offDegrees} away from the way it is going: all of it head-on, a creep side-on. */
    public static double heading(double offDegrees, boolean chasing) {
        double off = Math.min(180, Math.abs(wrap(offDegrees)));
        double floor = chasing ? CHASE_CREEP : CREEP;
        return Math.max(floor, Math.cos(Math.toRadians(Math.min(90, off))));
    }

    /** The pace kept {@code remaining} blocks from the end of the path ({@code NaN} when there is no end in view). */
    public static double arrival(double remaining) {
        if (Double.isNaN(remaining) || remaining >= ARRIVE) return 1;
        return Math.max(LAST_STEP, remaining / ARRIVE);
    }

    /** Next tick's pace, moving from {@code pace} toward {@code wanted}: gathered slowly, shed faster. */
    public static double ease(double pace, double wanted) {
        if (wanted > pace) return Math.min(wanted, pace + GAIN);
        return Math.max(wanted, pace - SHED);
    }

    /** An angle brought into -180..180. */
    public static double wrap(double degrees) {
        double d = degrees % 360;
        if (d >= 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }
}
