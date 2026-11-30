package com.cybersicilian.exile_command.logic;

import java.util.Locale;

/**
 * How readily a unit under orders fights. Aggressive chases foes well away from its post, defensive fights only
 * what comes near (the old HOLD), passive never fights: for civilians a commander wants out of the way.
 */
public enum Stance {
    AGGRESSIVE(16, 20), DEFENSIVE(6, 10), PASSIVE(0, 0);

    /** Foes this close to the post (holding) or to the unit (on the move) are taken on... */
    private final double engage;
    /** ...and chased no further than this. */
    private final double leash;

    Stance(double engage, double leash) {
        this.engage = engage;
        this.leash = leash;
    }

    /** Engage radius while holding a post. */
    public double engage() {
        return engage;
    }

    public double leash() {
        return leash;
    }

    /** Engage radius on the move (attack-move, patrol): at least {@link OrderRules#ON_THE_WAY} unless passive. */
    public double engageOnTheMove() {
        return this == PASSIVE ? 0 : Math.max(engage, OrderRules.ON_THE_WAY);
    }

    public boolean fights() {
        return this != PASSIVE;
    }

    /** The next stance in the cycle the stance key steps through. */
    public Stance next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Stance byId(String id) {
        for (Stance s : values()) if (s.id().equals(id)) return s;
        return DEFENSIVE;
    }
}
