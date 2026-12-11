package com.cybersicilian.exile_scp.gemcrab;

/** EX-005 Gem crab's numbers, in one place for the entity, the bestiary line and the tests. */
public final class GemCrabRules {
    private GemCrabRules() {}

    public static final float WIDTH = 0.8F;
    public static final float HEIGHT = 0.5F;
    public static final double HEALTH = 14.0;
    /** Slow on land, where it can do nothing but crawl. */
    public static final double SPEED = 0.15;
    public static final double PINCH = 2.0;
    /** How close a wader must come, measured from its body to the crab's, before the claw closes. */
    public static final double REACH = 2.0;
    /** How often it looks for a wader, in ticks. */
    public static final int LOOK_EVERY = 5;
    /** How far the held thing may drift before the claw slips. */
    public static final double LET_GO_RANGE = 3.5;
    /** A pinch lands this often while it holds, in ticks. */
    public static final int PINCH_EVERY = 20;
    /** The pull on what it holds each tick: down, and toward the crab. */
    public static final double SINK = 0.08;
    public static final double DRAG = 0.05;
    /** Natural spawns: still water out of the sky's sight, below this height. */
    public static final int SPAWN_BELOW = 50;
}
