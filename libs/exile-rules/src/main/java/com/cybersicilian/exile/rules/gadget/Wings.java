package com.cybersicilian.exile.rules.gadget;

import java.util.List;

/**
 * Wings (docs/accessories-catalogue.md; Ian, 2026-12-18: "Wings, grappling hooks, and jetpacks are all necessaries").
 * Worn on the back, as Terraria wears them: hold jump in the air to climb while stamina lasts, then keep it held to
 * glide down. Every pair climbs and glides; what tells one from another is its one {@link Verb}. Climb speed and beat
 * cost are the act's grade, not the verb. Pure rules, no game types.
 */
public final class Wings {
    /** What one pair does that no other does. */
    public enum Verb {
        /** The plain pair: climb and glide. */
        FLAP,
        /** Beats cost half in the dark. */
        DARK,
        /** No fall harms the wearer, wings spread or not. */
        SOFT,
        /** Sneak aloft to hang in place. */
        HOVER,
        /** Beats shed sparks: foes under the wearer catch fire. */
        SPARKS,
        /** Beats cost nothing in rain or storm. */
        RAIN,
        /** Beats drive the wearer the way they look, not straight up. */
        DART,
        /** A glide rests the wearer: stamina comes back on the wing. */
        REST
    }

    /** What the wearer's wings are doing this tick, as the client says and the server checks. */
    public enum Mode { NONE, CLIMB, GLIDE, HOVER }

    /**
     * One pair of wings.
     *
     * @param id    its item's path
     * @param act   the act it is made in
     * @param verb  its one verb
     * @param climb blocks a tick it climbs at
     * @param cost  stamina a second a climb costs
     */
    public record Wing(String id, int act, Verb verb, double climb, float cost) {}

    public static final List<Wing> ALL = List.of(
            new Wing("waxwing_pinions", 2, Verb.FLAP, 0.26, 34),
            new Wing("duskmoth_wings", 3, Verb.DARK, 0.28, 32),
            new Wing("samara_wings", 3, Verb.SOFT, 0.28, 32),
            new Wing("cavebat_wings", 4, Verb.HOVER, 0.30, 30),
            new Wing("cinder_wings", 5, Verb.SPARKS, 0.32, 28),
            new Wing("petrel_wings", 6, Verb.RAIN, 0.34, 26),
            new Wing("dragonfly_wings", 7, Verb.DART, 0.38, 24),
            new Wing("aurora_wings", 9, Verb.REST, 0.42, 20));

    /** The fastest a glide falls, in blocks a tick. */
    public static final double GLIDE_FALL = 0.12;
    /** Stamina a second a glide costs: little, but it keeps the wheel from refilling ({@link Verb#REST} glides free). */
    public static final float GLIDE_COST = 1.0f;
    /** A hover costs this share of a climb. */
    public static final float HOVER_SHARE = 0.4f;
    /** A beat in the dark costs this share ({@link Verb#DARK}); the dark is light below {@link #DARK_LIGHT}. */
    public static final float DARK_SHARE = 0.5f;
    public static final int DARK_LIGHT = 8;
    /** How fast a climb gathers: the share of the gap to full climb speed closed each tick. */
    public static final double GATHER = 0.25;
    /** Ticks off the ground before held jump spreads the wings, so a plain jump stays a jump. */
    public static final int AIR_TICKS = 5;
    /** How far under the wearer {@link Verb#SPARKS} reaches, and for how many seconds its fire burns. */
    public static final int SPARK_DEPTH = 5, SPARK_SECONDS = 3;

    private Wings() {}

    public static Wing byId(String id) {
        for (Wing w : ALL) if (w.id().equals(id)) return w;
        return null;
    }

    /** Stamina one tick in {@code mode} costs this pair, where the light is {@code light} and it rains or not. */
    public static float tickCost(Wing wing, Mode mode, int light, boolean rain) {
        float second = switch (mode) {
            case NONE -> 0;
            case GLIDE -> wing.verb() == Verb.REST ? 0 : GLIDE_COST;
            case HOVER -> wing.verb() == Verb.HOVER ? wing.cost() * HOVER_SHARE : 0;
            case CLIMB -> {
                if (wing.verb() == Verb.RAIN && rain) yield 0;
                yield wing.verb() == Verb.DARK && light < DARK_LIGHT ? wing.cost() * DARK_SHARE : wing.cost();
            }
        };
        return second / 20f;
    }

    /** Whether this pair can do {@code mode} at all (only {@link Verb#HOVER} hovers). */
    public static boolean allows(Wing wing, Mode mode) {
        return mode != Mode.HOVER || wing.verb() == Verb.HOVER;
    }

    /**
     * The wearer's velocity after one tick in {@code mode}: a climb gathers toward the pair's climb speed (along the
     * look for {@link Verb#DART}), a glide caps the fall, a hover holds height.
     *
     * @param v    velocity now
     * @param look the unit look vector
     */
    public static V step(Wing wing, Mode mode, V v, V look) {
        return switch (mode) {
            case NONE -> v;
            case GLIDE -> v.y() < -GLIDE_FALL ? new V(v.x(), -GLIDE_FALL, v.z()) : v;
            case HOVER -> new V(v.x(), v.y() * (1 - GATHER * 2), v.z());
            case CLIMB -> {
                if (wing.verb() == Verb.DART) {
                    V want = look.scale(wing.climb() * 1.5);
                    yield v.add(want.sub(v).scale(GATHER));
                }
                yield new V(v.x(), v.y() + (wing.climb() - v.y()) * GATHER, v.z());
            }
        };
    }
}
