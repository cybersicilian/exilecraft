package com.cybersicilian.exile_legends.seep;

/**
 * Wet ground (Living world idea 11), as a pure rule. Water-bearing stone is dormant until something is broken next to
 * it; then it becomes a seep that pushes water, one finite source at a time, into the open space beside it, until it
 * runs dry or someone seals every open face with a waterproof block. No Minecraft types.
 */
public final class SeepRules {
    private SeepRules() {}

    /** Water sources one seep gives before it runs dry. */
    public static final int MAX_WATER = 8;
    /** A seep only works while a player is this close (blocks). */
    public static final int PLAYER_RANGE = 32;

    /** What is on one face of the seep. */
    public enum Face {
        /** Air (or anything replaceable): the seep can push water here. */
        OPEN,
        /** Already water: this face is wet, nothing to push. */
        WATER,
        /** Natural stone, wet stone or another seep: the rock the water comes through. */
        STONE,
        /** A waterproof block (#exile_legends:seals): clay, packed mud, waxed copper. */
        SEAL,
        /** Anything else: blocks the face for now but does not seal it (cobble, dirt, planks leak). */
        OTHER
    }

    public enum Action { PUSH, SEALED, IDLE, DRY }

    /** What a seep does on one random tick: push water out of a face, go dormant (sealed), wait, or dry up. */
    public record Decision(Action action, int face) {
        static final Decision IDLE = new Decision(Action.IDLE, -1);
        static final Decision SEALED = new Decision(Action.SEALED, -1);
        static final Decision DRY = new Decision(Action.DRY, -1);
    }

    /** Face order: down, up, north, south, west, east (Minecraft's Direction order). */
    public static final int UP = 1;

    /**
     * Decides one tick. Sealed when every face that is not rock is a seal (and at least one is). Water goes out
     * sideways or down first; up only when nothing else is open. {@code roll} is any non-negative random int.
     */
    public static Decision decide(Face[] faces, int remaining, int roll) {
        if (remaining <= 0) return Decision.DRY;
        int seals = 0, openNonRock = 0;
        int open = 0, openNotUp = 0;
        for (int i = 0; i < faces.length; i++) {
            Face f = faces[i];
            if (f == Face.SEAL) seals++;
            else if (f != Face.STONE) openNonRock++;
            if (f == Face.OPEN) {
                open++;
                if (i != UP) openNotUp++;
            }
        }
        if (seals > 0 && openNonRock == 0) return Decision.SEALED;
        if (open == 0) return Decision.IDLE;
        boolean skipUp = openNotUp > 0;
        int pick = Math.floorMod(roll, skipUp ? openNotUp : open);
        for (int i = 0; i < faces.length; i++) {
            if (faces[i] != Face.OPEN || (skipUp && i == UP)) continue;
            if (pick-- == 0) return new Decision(Action.PUSH, i);
        }
        return Decision.IDLE;
    }
}
