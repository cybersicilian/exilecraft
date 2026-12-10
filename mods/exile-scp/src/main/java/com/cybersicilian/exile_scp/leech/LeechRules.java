package com.cybersicilian.exile_scp.leech;

/** EX-004 Power leech's numbers, in one place for the entity, the bestiary line and the tests. */
public final class LeechRules {
    private LeechRules() {}

    public static final float WIDTH = 0.4F;
    public static final float HEIGHT = 0.3F;
    public static final double HEALTH = 8.0;
    public static final double SPEED = 0.22;
    public static final double BITE = 1.0;
    /** How far it smells a powered block (a block entity holding FE), and how often it looks, in ticks. */
    public static final int SEEK_RANGE = 8;
    public static final int SEEK_EVERY = 20;
    /** Close enough to latch on: the distance from its feet to the block's centre. */
    public static final double LATCH_REACH = 1.6;
    /** FE it draws a tick while latched, and how many FE mend one health. */
    public static final int DRAIN_PER_TICK = 40;
    public static final int FE_PER_HEALTH = 400;
    /** Ticks of drawing nothing before it lets go of a flat battery. */
    public static final int STARVE_TICKS = 40;
}
