package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.regard.Regard;

/**
 * A townsperson's feeling toward one character, -100 (hostile) to 100 (devoted): the PERSON rows of the pack's one
 * regard rule ({@link Regard}, #2490 M3), kept on the townsperson. The arithmetic is {@link Regard}'s; this names the
 * deeds a townsperson feels.
 */
public final class Relationship {
    /** What a regard means; {@link Regard.Level}'s thresholds. */
    public enum Level {
        HOSTILE, WARY, NEUTRAL, FRIENDLY, TRUSTED, DEVOTED;

        public final int from = Regard.Level.values()[ordinal()].from;
    }

    /** What moves a relationship, and by how much. */
    public enum Event {
        /**
         * RAPPORT: a word only someone of the player's kind or calling could say (a dialogue tag's ask, once each).
         * IMPRESSED: saw the player work a skill at 99, with Overachiever's Humblebrag (once a day each, #2104).
         * ATTENDED: saw the player stand with the town at a wedding or a funeral (once a gathering, #1902), a
         * courting walk's worth.
         * SAW_AFFLICTION: saw the player's affliction show (the beast's shape, a vampire burning in the sun or feeding;
         * once a day each, Exile Legends' {@code AfflictionSightings}, #3058): prejudice, a broken order's worth and half.
         */
        TRADE(1), COURTED(3), RAPPORT(3), WORK_ORDER_DONE(8), LIKED_GIFT(5), DEFENDED_TOWN(10), RELIEF(12), DAILY_DRIFT(0),
        BROKEN_ORDER(-10), THEFT(-25), PARTED(-30), HARMED(-40), TOWN_STARVED(-3), IMPRESSED(1), ATTENDED(3),
        SAW_AFFLICTION(-15);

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
        if (event == Event.DAILY_DRIFT) return apply(value, event);
        return Regard.move(value, event.delta, warmth, roll);
    }

    public static int apply(int value, Event event) {
        // Feelings fade slowly toward neutral.
        return event == Event.DAILY_DRIFT ? Regard.fade(value, 0) : Regard.clamp(value + event.delta);
    }

    public static Level level(int value) {
        return Level.values()[Regard.level(value).ordinal()];
    }

    /** Price factor for this player: 0.8 at devoted (100), 1.2 at hostile (-100). */
    public static double priceFactor(int value) {
        return Regard.priceFactor(value);
    }

    public static int clamp(int v) {
        return Regard.clamp(v);
    }
}
