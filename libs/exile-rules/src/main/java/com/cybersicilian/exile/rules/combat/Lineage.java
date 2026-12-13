package com.cybersicilian.exile.rules.combat;

import java.util.Collection;
import java.util.TreeSet;

/**
 * Lineage, the Starforge's second verb (#1175; docs/progression/terraria/player-power.md thin spot 3): a tool built
 * with trophy parts from three or more rungs of the boss ladder remembers every keeper it was won from. Once woken at
 * the Starforge, each blow it lands is followed by an echo of the blow, and since the echo is the tool's own strike,
 * every trophy part's verb fires again in it. The echoes take the keepers in turn, oldest rung first, and fade as the
 * turn goes round: the first keeper's echo is the strongest, each after it fainter, then the round starts again. Pure.
 */
public final class Lineage {
    private Lineage() {}

    /** Rungs of the ladder a tool's trophy parts must span. */
    public static final int MIN_RUNGS = 3;
    /** The first keeper's echo, as a share of a full blow. */
    public static final double FIRST = 0.5;
    /** What each later keeper's echo keeps of the one before. */
    public static final double FADE = 0.75;
    /** No echo lands fainter than this. */
    public static final double FLOOR = 0.2;

    /** How many different rungs these trophy parts come from. */
    public static int rungs(Collection<Integer> partRungs) {
        return new TreeSet<>(partRungs).size();
    }

    /** Whether trophy parts from these rungs make a Lineage tool. */
    public static boolean spans(Collection<Integer> partRungs) {
        return rungs(partRungs) >= MIN_RUNGS;
    }

    /** Which keeper (0 is the oldest rung) answers hit number {@code hit}, counting from 0, on a tool of {@code keepers}. */
    public static int keeper(int hit, int keepers) {
        return keepers <= 0 ? 0 : Math.floorMod(hit, keepers);
    }

    /** The share of a full blow the echo after hit number {@code hit} lands. */
    public static double share(int hit, int keepers) {
        return Math.max(FLOOR, FIRST * Math.pow(FADE, keeper(hit, keepers)));
    }

    /**
     * The attack strength that lands {@code share} of a full blow: a melee hit scales its damage by
     * 0.2 + 0.8 x strength squared, and this is that curve turned round.
     */
    public static double strength(double share) {
        return Math.sqrt(Math.max(0.0, Math.min(1.0, share) - 0.2) / 0.8);
    }
}
