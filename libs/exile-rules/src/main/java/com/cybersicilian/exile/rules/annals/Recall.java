package com.cybersicilian.exile.rules.annals;

/**
 * How a historian comes by what happened (docs/history-skill.md). Standing where something happened gives a glimpse of
 * it: that it was, and what sort of thing it was. The level turns glimpses into knowledge.
 */
public final class Recall {
    /** How much of an event someone has. */
    public enum State { GLIMPSED, KNOWN }

    /** The History levels its unlocks come at. */
    public static final int MAJOR_AT = 20, BLANKS_AT = 45, ANY_AT = 70, WORD_AT = 99;
    /** Blocks around where something happened that still tell of it, before any bonus. */
    public static final int REACH = 24;
    /** Blocks around a place that count as here on the timeline, and around a living event that count as seeing it. */
    public static final int HERE = 256, WITNESS = 64;

    private Recall() {}

    /** What the ground itself tells someone standing where an event happened. */
    public static State onGround(int level, boolean major) {
        return level >= ANY_AT || major && level >= MAJOR_AT ? State.KNOWN : State.GLIMPSED;
    }

    /** How far off the ground still tells: {@code bonus} is the skill's (0.5 is half again), doubled by Ground Sense. */
    public static int reach(double bonus, boolean groundSense) {
        return (int) Math.round(REACH * (1 + Math.max(0, bonus)) * (groundSense ? 2 : 1));
    }

    /** New lines a day's reading of the Chronicle fixes in mind. */
    public static int linesADay(int level, boolean annalist) {
        return (4 + level / 10) * (annalist ? 2 : 1);
    }
}
