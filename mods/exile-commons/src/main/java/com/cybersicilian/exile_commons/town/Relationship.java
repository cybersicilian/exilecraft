package com.cybersicilian.exile_commons.town;

/** A townsperson's feeling toward one player, -100 (hostile) to 100 (devoted). */
public final class Relationship {
    public enum Level {
        HOSTILE(-100), WARY(-50), NEUTRAL(0), FRIENDLY(25), TRUSTED(60), DEVOTED(90);

        public final int from;

        Level(int from) {
            this.from = from;
        }
    }

    /** What moves a relationship, and by how much. */
    public enum Event {
        /** RAPPORT: a word only someone of the player's kind or calling could say (a dialogue tag's ask, once each). */
        TRADE(1), COURTED(3), RAPPORT(3), WORK_ORDER_DONE(8), LIKED_GIFT(5), DEFENDED_TOWN(10), RELIEF(12), DAILY_DRIFT(0),
        BROKEN_ORDER(-10), THEFT(-25), PARTED(-30), HARMED(-40), TOWN_STARVED(-3);

        public final int delta;

        Event(int delta) {
            this.delta = delta;
        }
    }

    /** A bond that keeps a townsperson's regard for a player from fading (Exile Legends: a spouse, #682). */
    @FunctionalInterface
    public interface Bond {
        boolean keeps(java.util.UUID person, java.util.UUID player);
    }

    /** Set by Exile Legends; without it every feeling fades. */
    public static volatile Bond bond = (person, player) -> false;

    /** Hears each deed a townsperson felt ({@link Townsperson#feel}), after their regard moved. */
    @FunctionalInterface
    public interface Witness {
        void felt(Townsperson person, java.util.UUID player, Event event);
    }

    /**
     * Set by Exile Legends, which keeps a deed worth telling as word of the player and passes it to the person's kin
     * and friends (docs/townsfolk-and-merchants.md § Word gets around). Without it nobody tells anyone.
     */
    public static volatile Witness witness = (person, player, event) -> { };

    /**
     * How much faster a player's good feelings grow: Trade's {@code trade.relationships} skill bonus (#1266), 0.5 at
     * level 99. Set by {@link com.cybersicilian.exile_commons.ExileCommons}; 0 (no player, no skill) until then.
     */
    public static volatile java.util.function.ToDoubleFunction<java.util.UUID> warmth = player -> 0;

    /** What a person feels toward a player before anything has happened between them. */
    @FunctionalInterface
    public interface FirstImpression {
        int of(Townsperson person, java.util.UUID player);
    }

    /**
     * Prejudice (docs/characters.md § Prejudice): a stranger's first impression of a player, from the character's
     * species and the person's {@link #people}. Set by {@link com.cybersicilian.exile_commons.ExileCommons}; 0 (no
     * prejudice) until then. Feelings start here and fade back here.
     */
    public static volatile FirstImpression firstImpression = (person, player) -> 0;

    /**
     * Which people a townsperson counts as for prejudice: a species' {@code regard} key. Townsfolk by default; Exile
     * Legends names an envoy's faction, so a faction's envoy judges a player as its own people do.
     */
    public static volatile java.util.function.Function<Townsperson, String> people = person -> "townsfolk";

    private Relationship() {
    }

    /**
     * Applies an event to a feeling, a good one grown by {@code warmth}: {@code delta * (1 + warmth)}, its fraction
     * kept as a chance of one more ({@code roll} in [0, 1)). Bad events and the daily drift are never scaled.
     */
    public static int apply(int value, Event event, double warmth, double roll) {
        if (event.delta <= 0 || warmth <= 0) return apply(value, event);
        double grown = event.delta * (1 + warmth);
        int delta = (int) Math.floor(grown) + (roll < grown - Math.floor(grown) ? 1 : 0);
        return clamp(value + delta);
    }

    public static int apply(int value, Event event) {
        if (event == Event.DAILY_DRIFT) {
            // Feelings fade slowly toward neutral.
            return value > 0 ? value - 1 : value < 0 ? value + 1 : 0;
        }
        return clamp(value + event.delta);
    }

    public static Level level(int value) {
        Level out = Level.HOSTILE;
        for (Level l : Level.values()) {
            if (value >= l.from) {
                out = l;
            }
        }
        return out;
    }

    /** Price factor for this player: 0.8 at devoted (100), 1.2 at hostile (-100). */
    public static double priceFactor(int value) {
        return 1.0 - clamp(value) / 500.0;
    }

    public static int clamp(int v) {
        return Math.max(-100, Math.min(100, v));
    }
}
