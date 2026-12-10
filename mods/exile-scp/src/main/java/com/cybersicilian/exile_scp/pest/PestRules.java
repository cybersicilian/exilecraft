package com.cybersicilian.exile_scp.pest;

/** EX-003 Pest's numbers, in one place for the entity, the bestiary line and the tests. */
public final class PestRules {
    private PestRules() {}

    public static final float WIDTH = 0.5F;
    public static final float HEIGHT = 0.4F;
    public static final double HEALTH = 6.0;
    public static final double SPEED = 0.32;
    public static final double BITE = 1.5;
    /** How far it sees prey; one that has prey rallies every pest within {@link #RALLY_RANGE}. */
    public static final double SIGHT = 20.0;
    public static final double RALLY_RANGE = 12.0;
    /** Chase speed, as a multiple of {@link #SPEED}. */
    public static final double CHASE = 1.3;
    /** Natural spawns: below this height, in the dark, never inside a village. */
    public static final int MAX_SPAWN_Y = 50;
}
