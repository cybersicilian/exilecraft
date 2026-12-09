package com.cybersicilian.exile.rules;

/**
 * How far a ranged shot strays from where it was aimed, by the shooter's level in the weapon's skill (Ian, 2026-12-06:
 * "ranged weapons harder to aim until you level up their respective skill, a la Abiotic Factor"). A novice's shot
 * wanders up to {@link #NOVICE} degrees; the wander shrinks along a square curve, fast at first and slower near the
 * end, and is gone at {@link #STEADY}. The game draws each shot's stray from a normal spread of this width
 * (docs/combat.md § Aim), on top of the weapon's own spread.
 */
public final class AimSpread {
    /** A level-1 shooter's spread, in degrees (one standard deviation of the stray). */
    public static final double NOVICE = 6.0;
    /** The skill level from which shots go true. */
    public static final int STEADY = 60;
    /** No stray beyond this many spreads, so a novice's shot still heads the right way. */
    public static final double CLAMP = 2.5;

    /**
     * A heavy gun's spread (degrees, one standard deviation) fired while walking or sprinting, whatever the skill
     * (Gunnery's Hip Brace takes it away). Wide enough that a sweep on the move misses more than it hits.
     */
    public static final double ON_THE_MOVE = 8.0;

    private AimSpread() {}

    /** The spread (degrees) at a skill level: {@link #NOVICE} at level 1, falling to 0 at {@link #STEADY}. */
    public static double degrees(int level) {
        if (level >= STEADY) return 0;
        double left = 1 - (Math.max(1, level) - 1) / (double) (STEADY - 1);
        return NOVICE * left * left;
    }

    /** One shot's stray in degrees, from a standard normal draw {@code gaussian}, clamped to {@link #CLAMP} spreads. */
    public static double stray(int level, double gaussian) {
        return degrees(level) * Math.max(-CLAMP, Math.min(CLAMP, gaussian));
    }

    /** A heavy gun's stray on the move, in degrees, from a standard normal draw, clamped like {@link #stray}. */
    public static double onTheMove(double gaussian) {
        return ON_THE_MOVE * Math.max(-CLAMP, Math.min(CLAMP, gaussian));
    }
}
