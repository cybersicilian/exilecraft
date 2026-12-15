package com.cybersicilian.exile.rules.realm.calc;

/**
 * The numbers of the realms' diplomacy (docs/plans/realm-politics-deepening.md phases 4 to 6; #1916, #1917, #1918).
 * Constants here and not in {@code Tuning}, as the trade law's are: {@code Tuning} rides in every saved record.
 */
public final class Diplomacy {
    private Diplomacy() {
    }

    /** Standing at which two bordering realms treat for open roads. */
    public static final int TRADE_AT = 40;
    /** Standing at which a realm takes a trade pact a player house asks of it. */
    public static final int TRADE_ASKED_AT = 20;
    /** Standing below which a trade pact is broken off. */
    public static final int TRADE_BREAK = 10;
    /** Seasons a trade pact runs before it must be made again. */
    public static final int TRADE_TURNS = 40;
    /** What a trade pact adds to standing. */
    public static final int TRADE_STANDING = 10;

    /** A realm this many times a neighbour's power may take it as a tributary. */
    public static final int TRIBUTE_POWER = 3;
    /** The chance each season, permille, that a realm so placed asks for tribute. */
    public static final int TRIBUTE_ASK_PERMILLE = 50;
    /** Standing at or above which the weaker realm pays rather than refuse. */
    public static final int TRIBUTE_ACCEPT_AT = -20;
    /** Standing below which a tributary stops paying. */
    public static final int TRIBUTE_BREAK = -40;
    /** The share of its seat's income a tributary renders each season, permille. */
    public static final int TRIBUTE_RATE = 100;
    /** Seasons a tribute runs before it must be sworn again. */
    public static final int TRIBUTE_TURNS = 80;

    /** What the goodwill of a gift adds to standing. */
    public static final int GOODWILL_STANDING = 10;
    /** Seasons a gift is remembered. */
    public static final int GOODWILL_TURNS = 8;
    /** A gift counts when it is worth at least this share of the receiving seat's seasonal income, permille. */
    public static final int GIFT_NOTICED = 100;
    /** The share of its seat's purse a realm sends as a gift, permille. */
    public static final int GIFT_PURSE = 50;
    /** The chance each season, permille, that a realm on cool terms with a neighbour sends one. */
    public static final int GIFT_SEND_PERMILLE = 100;
    /** Standing below which a realm thinks of mending things with a gift, and the floor under which it won't. */
    public static final int GIFT_BELOW = 20;
    public static final int GIFT_ABOVE = -40;

    /** Whether a tributary has grown past paying: more than two thirds of its protector's power. */
    public static boolean outgrown(long payer, long protector) {
        return payer * 3 > protector * 2;
    }

    /** Whether a gift of {@code copper} is noticed by a seat with this seasonal income. */
    public static boolean noticed(long copper, long income) {
        return copper >= Math.max(1, income * GIFT_NOTICED / 1000);
    }
}
