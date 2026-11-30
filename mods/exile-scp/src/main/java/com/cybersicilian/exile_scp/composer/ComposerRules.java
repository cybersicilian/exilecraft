package com.cybersicilian.exile_scp.composer;

/**
 * EX-002 Composer's numbers, apart from the entity so they can be tested. It is tall, deaf, and nearly unkillable:
 * only a blast hurts it. It hunts what it sees, can't fit through a door, and reaches through one.
 */
public final class ComposerRules {
    private ComposerRules() {}

    /** Its body: too tall for any doorway under four blocks. */
    public static final float WIDTH = 1.0F;
    public static final float HEIGHT = 3.3F;
    public static final double HEALTH = 40.0;
    /** Wandering and hunting speeds (attribute and chase multiplier): a hunt is about a sprint. */
    public static final double SPEED = 0.24;
    public static final double CHASE = 1.2;
    /** How far it sees, and how long out of sight before it gives up the hunt (ticks). */
    public static final double SIGHT = 40.0;
    public static final int GIVE_UP_TICKS = 100;
    /** The grab: in front of it and this close, after a wind-up you can see coming; it kills. */
    public static final double GRAB_RANGE = 2.2;
    public static final int GRAB_WINDUP = 12;
    public static final float GRAB_DAMAGE = 1000.0F;
    /** The smack: a long arm's swing, reaching through a doorway. */
    public static final double SMACK_RANGE = 3.6;
    public static final float SMACK_DAMAGE = 10.0F;
    /** The stomp: when you are right behind it. */
    public static final double STOMP_RANGE = 2.0;
    public static final float STOMP_DAMAGE = 6.0F;
    public static final int ATTACK_COOLDOWN = 30;
    /** Anything but a blast only staggers it for this many ticks. */
    public static final int STAGGER_TICKS = 15;
    /** Blasts hurt it this many times over: a creeper's or a shell's blast nearly kills it, two do. */
    public static final float BLAST_MULTIPLIER = 3.0F;
    /** How close another Composer may be for one to spawn. */
    public static final double SPAWN_SPACING = 40.0;

    /** Which attack it makes on a target it can see, or none. {@code facing} is the dot of its look with the way to the target. */
    public enum Attack { NONE, GRAB, SMACK, STOMP }

    public static Attack choose(double distance, double facing) {
        if (facing > 0.5 && distance <= GRAB_RANGE) return Attack.GRAB;
        if (facing > 0.0 && distance <= SMACK_RANGE) return Attack.SMACK;
        if (facing <= 0.0 && distance <= STOMP_RANGE) return Attack.STOMP;
        return Attack.NONE;
    }

    /** Whether it fits through an opening this many blocks tall. */
    public static boolean fitsThrough(int openingHeight) { return openingHeight >= Math.ceil(HEIGHT); }
}
