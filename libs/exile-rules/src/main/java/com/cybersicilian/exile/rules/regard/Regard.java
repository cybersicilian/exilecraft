package com.cybersicilian.exile.rules.regard;

import java.util.UUID;

/**
 * Regard: how one holder feels about one subject, -100 (hostile) to 100 (devoted), the one rule behind every standing
 * in the pack (#2490 M3). A holder is a character ({@code Characters.id}) or a town; a subject is a town, a townsperson,
 * a faction, a house or a figure. Every standing moves by the same arithmetic here: a deed's delta, good deeds grown by
 * the holder's warmth (Trade's relationships bonus), fading a point a day toward where it began.
 *
 * <p>Where each kind of row lives: a townsperson's regard for a character stays on the townsperson (Commons
 * {@code Townsperson.relationships}, carried with the town's ledger and the economy's database), a town's average of its
 * people is its standing ({@code Settlement.standing}), a town's standing with a faction stays Legends'
 * {@code FactionStandings} (its own tiers, gift allowance and locks). Everything a character holds toward a faction, a
 * house or a figure (core-faction standing #2112, opinion between people #2314) is a row of Exile Core's one
 * {@code RegardLedger}. New standings are ledger rows of an existing kind, never a new store. Crime's heat is not
 * regard: it fades by the day with warrants and courts (Commons {@code LawData}). Pure: no Minecraft types.
 */
public final class Regard {
    public static final int MIN = -100, MAX = 100;

    /** What a subject is. */
    public enum Kind { TOWN, PERSON, FACTION, HOUSE, FIGURE }

    /** The one a holder regards. */
    public record Subject(Kind kind, String id) {
        public static Subject of(Kind kind, UUID id) {
            return new Subject(kind, id.toString());
        }
    }

    /** One row: who holds the regard, and toward whom. */
    public record Key(UUID holder, Subject subject) {
    }

    /** What a standing means, on every kind of row. */
    public enum Level {
        HOSTILE(-100), WARY(-50), NEUTRAL(0), FRIENDLY(25), TRUSTED(60), DEVOTED(90);

        public final int from;

        Level(int from) {
            this.from = from;
        }
    }

    private Regard() {
    }

    /**
     * A regard moved by {@code delta}: a good deed grown by {@code warmth} ({@code delta * (1 + warmth)}, its fraction
     * kept as a chance of one more, {@code roll} in [0, 1)); a bad one never scaled.
     */
    public static int move(int value, int delta, double warmth, double roll) {
        if (delta <= 0 || warmth <= 0) return clamp(value + delta);
        double grown = delta * (1 + warmth);
        int whole = (int) Math.floor(grown) + (roll < grown - Math.floor(grown) ? 1 : 0);
        return clamp(value + whole);
    }

    /** A day's fading: one point back toward {@code rest} (where the regard began: a first impression, a file's start). */
    public static int fade(int value, int rest) {
        return value > rest ? value - 1 : value < rest ? value + 1 : value;
    }

    public static Level level(int value) {
        Level out = Level.HOSTILE;
        for (Level l : Level.values()) if (value >= l.from) out = l;
        return out;
    }

    /** Price factor a regard gives: 0.8 at devoted (100), 1.2 at hostile (-100). */
    public static double priceFactor(int value) {
        return 1.0 - clamp(value) / 500.0;
    }

    /**
     * Trade moves regard by what it was worth (#2508, after Millénaire's reputation-per-coin): one point per
     * {@link #COPPER_PER_POINT} of goods bought or sold, goods given for nothing {@link #DONATION} times that, at most
     * {@link #DEAL_CAP} points from one deal so the bounded scale is earned over many visits, not one cart.
     */
    public static final long COPPER_PER_POINT = 100;
    public static final int DONATION = 4, DEAL_CAP = 8;

    /** Below this a holder won't trade with the one they regard at all (Millénaire's boycott): {@link Level#WARY}. */
    public static final int TRADE_FLOOR = Level.WARY.from;

    public static boolean trades(int value) {
        return value >= TRADE_FLOOR;
    }

    /**
     * The regard a deal of {@code copper} earns: its points, a fraction kept as a chance of one more ({@code roll} in
     * [0, 1)), times {@link #DONATION} when {@code donated}, capped at {@link #DEAL_CAP}; 0 for nothing traded.
     */
    public static int traded(long copper, boolean donated, double roll) {
        if (copper <= 0) return 0;
        double points = (double) copper / COPPER_PER_POINT * (donated ? DONATION : 1);
        int whole = (int) Math.min(DEAL_CAP, Math.floor(points));
        if (whole < DEAL_CAP && roll < points - Math.floor(points)) whole++;
        return whole;
    }

    public static int clamp(int v) {
        return Math.max(MIN, Math.min(MAX, v));
    }
}
