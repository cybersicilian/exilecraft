package com.cybersicilian.exile_legends.raids;

import java.util.Map;

/** How a raider died, read from its damage type by the glue. */
public enum DeathCause {
    FIRE, PROJECTILE, MELEE, FALL, DROWNING, EXPLOSION, OTHER;

    /**
     * The cause that killed most of a force, by its {@code losses}; ties go to the first in this order. OTHER if none.
     * A band's leader and an invasion's repeat both learn from it.
     */
    public static DeathCause worst(Map<DeathCause, Integer> losses) {
        DeathCause worst = OTHER;
        int most = 0;
        for (DeathCause c : values()) {
            int n = losses.getOrDefault(c, 0);
            if (n > most) {
                worst = c;
                most = n;
            }
        }
        return worst;
    }

    /** The trick a leader learns from losing its band this way. */
    public Trick lesson() {
        return switch (this) {
            case FIRE -> Trick.FIRE_WARD;
            case PROJECTILE -> Trick.SHIELDS;
            case MELEE -> Trick.RANGED;
            case FALL, DROWNING -> Trick.CLIMBERS;
            case EXPLOSION, OTHER -> Trick.SAPPERS;
        };
    }
}
