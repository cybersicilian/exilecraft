package com.cybersicilian.exile.rules.story;

/**
 * The one pace over people's doings (docs/exile-ai.md § The pace, #1718): rise, peak, rest, as RimWorld's storyteller
 * keeps it, over one {@link Tension} per place. Raid bands, invasions, plots' strikes and trouble events ask before
 * they start, and before any herald or sign is given. The pace only says "not yet": it never adds, picks or cancels
 * a threat, and storms and beasts are counted but never held. Pure and deterministic.
 */
public final class Pacing {
    /**
     * The numbers.
     *
     * @param rest       seen days of rest after a blow; a place just met starts with one
     * @param longRest   seen days of rest after a second blow within {@code window}
     * @param window     seen days within which two blows make a peak
     * @param rise       what each quiet seen day past the rest adds to the odds of what wants to come
     * @param riseCap    the most the rise adds
     * @param cut        the share of raid pressure a full hurt takes off
     * @param healDays   seen days a full hurt takes to heal
     * @param reliefRate how many times faster it heals once relief is met
     */
    public record Config(int rest, int longRest, int window, double rise, double riseCap, double cut, int healDays,
                         double reliefRate) {
        public static Config defaults() {
            return new Config(5, 10, 14, 0.10, 0.5, 0.5, 14, 2);
        }
    }

    /** Below this a hurt is healed (rounding). */
    private static final double HEALED = 1e-9;

    private final Config config;

    public Pacing(Config config) {
        this.config = config;
    }

    public static Pacing defaults() {
        return new Pacing(Config.defaults());
    }

    /** A place just met: it starts with a rest. */
    public Tension fresh() {
        return new Tension(0, Tension.NO_DAY, config.rest(), -1, "", 0, 0, false);
    }

    /** A player is near on world day {@code day}: it counts once, and a hurt heals by it. */
    public Tension seen(Tension t, long day) {
        if (day == t.lastDay()) return t;
        double healed = t.hurt() - (t.relieved() ? config.reliefRate() : 1) / config.healDays();
        return new Tension(t.seen() + 1, day, t.restUntil(), t.first(), t.last(), t.lastRest(), t.hurt(), t.relieved())
                .hurt(healed < HEALED ? 0 : healed, t.relieved());
    }

    public boolean rested(Tension t) {
        return t.seen() >= t.restUntil();
    }

    /** Whether {@code blow} may start (be heralded, be signed) here now. What the world does is never held. */
    public boolean may(Tension t, Blow blow) {
        return !blow.people() || rested(t);
    }

    /** Whether an event of this tone may come here now: in a rest only kindness and news do. */
    public boolean may(Tension t, Tone tone) {
        return switch (tone) {
            case KINDNESS, NEWS -> true;
            case TROUBLE, THREAT -> rested(t);
        };
    }

    /** Whether a kindness should come before anything else: the place is still hurt. */
    public boolean kindnessFirst(Tension t) {
        return t.hurt() > 0;
    }

    /**
     * A blow falls (or its herald sounds, or its sign is given). The same {@code id} again while its rest lasts is the
     * same trouble going on: the rest starts over, and it counts once.
     */
    public Tension blow(Tension t, Blow blow, String id) {
        String key = blow.name() + "/" + id;
        if (key.equals(t.last()) && !rested(t)) return t.rest(t.seen() + t.lastRest());
        boolean peak = t.first() >= 0 && t.seen() - t.first() <= config.window();
        int rest = peak ? config.longRest() : config.rest();
        return new Tension(t.seen(), t.lastDay(), Math.max(t.restUntil(), t.seen() + rest), peak ? -1 : t.seen(), key,
                rest, t.hurt(), t.relieved());
    }

    /** {@code base} odds (of what already wants to come), raised by the quiet since the rest and at most {@code cap}. */
    public double odds(Tension t, double base, double cap) {
        double quiet = Math.max(0, t.seen() - t.restUntil());
        return Math.min(cap, base * (1 + Math.min(config.riseCap(), config.rise() * quiet)));
    }

    /** A hurt of {@code amount} (a sack is 1); it heals from the start again, unrelieved. */
    public Tension hurt(Tension t, double amount) {
        return t.hurt(Math.min(1, t.hurt() + Math.max(0, amount)), false);
    }

    /** Relief was met: what hurt is left heals faster. */
    public Tension relieved(Tension t) {
        return t.hurt(t.hurt(), true);
    }

    /** Raid pressure as a hurt place feels it (#1719). */
    public double ease(Tension t, double pressure) {
        return pressure * (1 - config.cut() * t.hurt());
    }
}
