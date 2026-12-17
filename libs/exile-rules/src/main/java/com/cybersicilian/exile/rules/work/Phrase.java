package com.cybersicilian.exile.rules.work;

/**
 * The rhythm of a kind of hand work (docs/station-work.md § Working in time): how long each beat of it waits for the
 * next stroke, as a share of the station's tempo. Shares average one, so every phrase takes as long as an even beat and
 * pays the same. The whole phrase struck in time ends in a flourish. Pure rule, no Minecraft.
 */
public enum Phrase {
    /** A cradle rocked: the same beat all the way. */
    EVEN(1, 1, 1, 1),
    /** Two taps to set it, a wind-up, and the blow quick after. */
    HAMMER(1, 1, 1.35f, 0.65f),
    /** A wheel gathering speed, then let run down. */
    CRANK(1.3f, 1.1f, 0.9f, 0.7f),
    /** A long push and a short draw, twice. */
    SAW(1.3f, 0.7f, 1.3f, 0.7f),
    /** Round, round, and a quick turn back. */
    STIR(1.15f, 1.15f, 0.7f),
    /** A deep breath and two short ones. */
    BELLOWS(1.5f, 0.75f, 0.75f);

    private static final Phrase[] ALL = values();
    /** No beat is shorter than this many ticks: a held button strikes every {@link Cadence#HELD_GAP}. */
    static final int SHORTEST = 8;

    private final float[] shares;

    Phrase(float... shares) { this.shares = shares; }

    /** Beats in it. */
    public int beats() { return shares.length; }

    /** Ticks from the stroke at {@code beat} to the next one, at a station of {@code tempo} ticks. */
    public int gap(int beat, int tempo) { return Math.max(SHORTEST, Math.round(shares[beat % shares.length] * tempo)); }

    /** The phrase of that number, or {@link #EVEN} from a newer server. */
    public static Phrase of(int ordinal) { return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : EVEN; }
}
