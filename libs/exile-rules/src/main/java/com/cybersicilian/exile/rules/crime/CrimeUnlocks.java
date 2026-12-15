package com.cybersicilian.exile.rules.crime;

/**
 * The crime skills' level unlocks that are one plain rule each (#1501, docs/progression/skills-niche-6.md): Doing
 * Time's Shiv and Escape Artist, Rustling's Rebrand and Stampede, Lying's Wrong Guy, and Intimidation's Make an
 * Example, Shakedown and Protection. Each is a thing done, never a number shown; the mods ask here whether it holds.
 */
public final class CrimeUnlocks {
    /** Doing Time: a blade from the cell's bed frame, and the lock that gives at the first dawn. */
    public static final int SHIV = 45, ESCAPE_ARTIST = 99;
    /** Rustling: an animal marked over in its own pen, and a pen spooked. */
    public static final int REBRAND = 45, STAMPEDE = 70;
    /** How near a pen's animals a shot must land, how far they scatter from, and how long the town is busy. */
    public static final double STAMPEDE_SPOOK = 5, STAMPEDE_REACH = 10;
    public static final long STAMPEDE_TICKS = 1200;
    /** Lying: who saw you from beyond this many blocks, or in light this dim or dimmer, names a stranger. */
    public static final int WRONG_GUY = 70, WRONG_GUY_DARK = 7;
    public static final double WRONG_GUY_FAR = 16;
    /** Intimidation: the rest of a pack within this reach flee one of theirs struck down. */
    public static final int SHAKEDOWN = 45, MAKE_AN_EXAMPLE = 70, PROTECTION = 99;
    public static final double EXAMPLE_REACH = 12;
    /** A shaken keeper sells at a third off; a keeper under protection pays this much each week. */
    public static final double SHAKEDOWN_PRICE = 2.0 / 3.0;
    public static final long PROTECTION_COPPER = 40;
    public static final long PROTECTION_DAYS = 7;

    private CrimeUnlocks() {}

    /** Shiv: a prisoner of {@code level} pulls one blade from the bed frame a sentence. */
    public static boolean shivs(int level, boolean made) {
        return level >= SHIV && !made;
    }

    /** Escape Artist: the cell's lock gives on each dawn after the day {@code jailed}, once a day ({@code gave}). */
    public static boolean slips(int level, long jailed, long today, long gave) {
        return level >= ESCAPE_ARTIST && jailed >= 0 && today > jailed && gave != today;
    }

    /** Rebrand: a town's animal marked over (sheared, dyed) by a rustler of {@code level} is the town's no longer. */
    public static boolean rebrands(int level, boolean townMarked) {
        return level >= REBRAND && townMarked;
    }

    /** Stampede: whether a pen spooked at {@code spooked} still has the town busy at {@code now}. */
    public static boolean busy(long spooked, long now) {
        return now >= spooked && now - spooked < STAMPEDE_TICKS;
    }

    /** How many of {@code herd} led off the town's ground it counts stolen: one goes unmissed in a stampede. */
    public static int missed(int herd, boolean stampede) {
        return Math.max(0, herd - (stampede ? 1 : 0));
    }

    /** Wrong Guy: a witness {@code blocks} off, with {@code light} on the liar, names a stranger. */
    public static boolean stranger(int level, double blocks, int light) {
        return level >= WRONG_GUY && (blocks > WRONG_GUY_FAR || light <= WRONG_GUY_DARK);
    }

    /** Make an Example: one of the fallen foe's own kind, {@code blocks} off, not a boss, flees. */
    public static boolean flees(int level, boolean sameKind, boolean boss, double blocks) {
        return level >= MAKE_AN_EXAMPLE && sameKind && !boss && blocks <= EXAMPLE_REACH;
    }

    /** Shakedown: the markup a keeper asks of someone who shook them down today. */
    public static double shaken(double markup, boolean shakenToday) {
        return shakenToday ? markup * SHAKEDOWN_PRICE : markup;
    }

    /** Protection: whether a week has passed since the keeper last paid ({@code paid}; never: below zero). */
    public static boolean protectionDue(long paid, long today) {
        return paid < 0 || today - paid >= PROTECTION_DAYS;
    }

    /** What a week's protection brings from a till holding {@code treasury}: all of it or nothing. */
    public static long protection(long treasury) {
        return treasury >= PROTECTION_COPPER ? PROTECTION_COPPER : 0;
    }
}
