package com.cybersicilian.exile.rules.crime;

/**
 * The prisoner a town keeps in a cell that holds a player (docs/crime/watch.md § The other prisoner; Ian, 2026-12-14:
 * "spawn an NPC prisoner in occupied cells"). Pure: the body, its talk and its fists are Exile Commons'
 * {@code law/watch/Inmates}.
 */
public final class InmateRules {
    /** How many things the prisoner has to say when used ({@code exile_commons.watch.inmate.say.N}, from 1). */
    public static final int LINES = 4;
    /** Blocks from the cell's floor spot the prisoner keeps to. */
    public static final int ROAM = 2;
    /** The prisoner lets a foe go once it is this far off (blocks): it never follows one out of the cell. */
    public static final double REACH = 8;

    private InmateRules() {}

    /**
     * Whether a cell has its other prisoner: only while a player is serving a sentence there, online and inside it.
     * Served, broken out of, pardoned or left by logging out, the cell is empty and the prisoner goes.
     */
    public static boolean kept(boolean serving, boolean online, boolean inside) {
        return serving && online && inside;
    }

    /**
     * Yard Rules (Doing Time's branch perk): whether the prisoner takes the side of a struck player against whoever
     * struck them.
     *
     * @param struckServesHere   the struck player is serving their sentence in this prisoner's cell, and is in it
     * @param struckHasYardRules the struck player has the perk
     * @param strikerIsInmate    the blow came from the prisoner (or from the struck player's own hand)
     * @param strikerIsYardMate  the striker is another player serving in the same cell who has the perk too: the
     *                           prisoner stays out of a quarrel between two it would side with
     */
    public static boolean sides(boolean struckServesHere, boolean struckHasYardRules, boolean strikerIsInmate,
                                boolean strikerIsYardMate) {
        return struckServesHere && struckHasYardRules && !strikerIsInmate && !strikerIsYardMate;
    }

    /** Whether the prisoner keeps after a foe: alive, in the cell's dimension, and within {@link #REACH} of the cell. */
    public static boolean keepsAfter(boolean foeAlive, boolean sameDimension, double distanceFromCell) {
        return foeAlive && sameDimension && distanceFromCell <= REACH;
    }

    /**
     * Which line the prisoner says to a use, 1 to {@link #LINES}: the next one each time, starting from one set by the
     * sentence, so two visits to the same cell don't open alike and no line repeats until all are said.
     */
    public static int line(long sentenceSeed, int timesAsked) {
        return (int) Math.floorMod(sentenceSeed + Math.max(0, timesAsked), (long) LINES) + 1;
    }
}
