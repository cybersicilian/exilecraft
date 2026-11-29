package com.cybersicilian.exile_legends.raids;

/** How a raider died, read from its damage type by the glue. */
public enum DeathCause {
    FIRE, PROJECTILE, MELEE, FALL, DROWNING, EXPLOSION, OTHER;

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
