package com.cybersicilian.exile.rules.company;

/**
 * The rubber band (docs/companies.md § The rubber band; a server setting): a character may get only so far ahead of
 * its party's average character level. Past that, skill XP it earns is not lost but held in a cache, skill by skill,
 * and it levels no further by its own XP. Once there is headroom again, each award in a skill pays back
 * {@link Settings#payback} of itself more from that skill's cache until the cache is empty. The cache gives no XP of
 * its own: it only makes the character level faster, later.
 */
public final class RubberBand {
    /**
     * {@code lead}: how far past the party's average level a character may go, as a share of it (0.25 = 25%);
     * {@code minLead}: the levels of lead always allowed, so a young party isn't held at level 2; {@code payback}:
     * the share of each award added from the cache once there is room (0.5 = 50% faster).
     */
    public record Settings(boolean on, double lead, int minLead, double payback) {
        public static final Settings DEFAULTS = new Settings(true, 0.25, 5, 0.5);
    }

    /** What an award of skill XP comes to: what the skill gets now, what goes into the cache, and what came out of it. */
    public record Split(long toSkill, long cached, long paidBack) {
        public static final Split NONE = new Split(0, 0, 0);
    }

    private RubberBand() {}

    /** The highest character level a member may reach by its own XP in a party averaging {@code average}. */
    public static int ceiling(double average, Settings s) {
        return (int) Math.floor(Math.max(average * (1 + Math.max(0, s.lead())), average + Math.max(0, s.minLead())));
    }

    /** Whether a member at {@code level} is held: on, in a party of two or more, and at or past the ceiling. */
    public static boolean held(int level, double average, int partySize, Settings s) {
        return s.on() && partySize >= 2 && level >= ceiling(average, s);
    }

    /** Splits an award of {@code xp} for a character {@code held} or not, with {@code cache} held in that skill. */
    public static Split split(long xp, long cache, boolean held, Settings s) {
        if (xp <= 0) return Split.NONE;
        if (held) return new Split(0, xp, 0);
        long bonus = Math.min(Math.max(0, cache), (long) Math.floor(xp * Math.max(0, s.payback())));
        return new Split(xp + bonus, 0, bonus);
    }
}
