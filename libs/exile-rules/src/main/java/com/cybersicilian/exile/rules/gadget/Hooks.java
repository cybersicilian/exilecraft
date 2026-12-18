package com.cybersicilian.exile.rules.gadget;

import java.util.List;

/**
 * Grappling hooks (docs/accessories-catalogue.md): a family in place of the one ParCool hook. Held in either hand and
 * thrown with the use key; the line's reach grows with Agility ({@code AgilityRules.grappleReach}). Each hook has one
 * {@link Verb}: what the line does once it holds. Pure rules, no game types.
 */
public final class Hooks {
    public enum Verb {
        /** Draws you to the point and holds you there. */
        PULL,
        /** The line keeps its length: you swing on it. */
        SWING,
        /** Bites creatures too: small ones come to you, you go to big ones. */
        CATCH,
        /** Elastic: it flings you past the point and lets go. */
        SLING,
        /** A winch: jump winds in, sneak pays out, and you hang where you stop. */
        REEL,
        /** Holds in open air at the end of its reach. */
        AIR
    }

    /**
     * One hook.
     *
     * @param id    its item's path
     * @param act   the act it is made in
     * @param verb  its one verb
     * @param reach blocks the line reaches at Agility 50
     * @param speed blocks a tick it draws or winds at
     */
    public record Hook(String id, int act, Verb verb, double reach, double speed) {}

    public static final List<Hook> ALL = List.of(
            new Hook("hemp_grapnel", 1, Verb.PULL, 12, 0.55),
            new Hook("silk_line", 3, Verb.SWING, 16, 0.0),
            new Hook("barbed_grapnel", 4, Verb.CATCH, 16, 0.7),
            new Hook("sinew_sling", 5, Verb.SLING, 18, 1.5),
            new Hook("reel_winch", 6, Verb.REEL, 24, 0.3),
            new Hook("void_anchor", 8, Verb.AIR, 24, 0.9));

    /** How near the point a drawn wearer stops and hangs. */
    public static final double HANG = 1.4;
    /** How near the point a sling lets go. */
    public static final double SLING_RELEASE = 2.5;
    /** The shortest a winch winds its line. */
    public static final double MIN_LINE = 1.5;
    /** A line breaks when the wearer is this many times its reach from the point. */
    public static final double BREAK = 1.5;
    /** The hop a wearer gets letting go with jump. */
    public static final double HOP = 0.42;

    private Hooks() {}

    public static Hook byId(String id) {
        for (Hook h : ALL) if (h.id().equals(id)) return h;
        return null;
    }

    /**
     * One tick on the line.
     *
     * @param velocity the wearer's velocity after the tick
     * @param length   the line's length after it
     * @param release  whether the line lets go
     */
    public record Step(V velocity, double length, boolean release) {}

    /**
     * What a held line does to its wearer this tick.
     *
     * @param pos    where the wearer is (the point the line ties to)
     * @param v      their velocity, gravity already in it
     * @param anchor where the hook holds
     * @param length the line's length now
     * @param reach  the most line there is
     * @param jump   whether jump is held
     * @param sneak  whether sneak is held
     */
    public static Step step(Hook hook, V pos, V v, V anchor, double length, double reach, boolean jump, boolean sneak) {
        V to = anchor.sub(pos);
        double dist = to.length();
        V dir = to.unit();
        if (dist > reach * BREAK) return new Step(v, length, true);
        switch (hook.verb()) {
            case PULL, CATCH, AIR -> {
                if (jump) return new Step(new V(v.x(), Math.max(v.y(), HOP), v.z()), length, true);
                if (dist <= HANG) return new Step(V.ZERO, dist, false);
                return new Step(dir.scale(Math.min(hook.speed(), dist)), dist, false);
            }
            case SLING -> {
                if (dist <= SLING_RELEASE) return new Step(v, dist, true);
                // the pull grows with the stretch, as a drawn cord's does
                double pull = hook.speed() * Math.min(1.0, 0.25 + dist / reach);
                double toward = Math.max(v.dot(dir), 0);
                // it only ever speeds the wearer up: what they have gathered they keep, to be flung with
                double drawn = toward < pull ? toward + (pull - toward) * 0.35 : toward;
                V across = v.sub(dir.scale(v.dot(dir)));
                return new Step(dir.scale(drawn).add(across.scale(0.6)), dist, false);
            }
            case SWING -> {
                if (jump) return new Step(new V(v.x() * 1.15, Math.max(v.y(), 0) + HOP * 0.6, v.z() * 1.15), length, true);
                return new Step(taut(pos, v, anchor, length), length, false);
            }
            case REEL -> {
                double line = length;
                if (jump) line = Math.max(MIN_LINE, line - hook.speed());
                else if (sneak) line = Math.min(reach, line + hook.speed());
                V held = taut(pos, v, anchor, line);
                // a winch holds its load still: the swing dies away
                return new Step(held.scale(0.9), line, false);
            }
        }
        return new Step(v, length, false);
    }

    /**
     * A taut line: past its length the wearer can't move away from the point, and is drawn back to the line's end.
     * Inside its length the line is slack and does nothing.
     */
    static V taut(V pos, V v, V anchor, double length) {
        V to = anchor.sub(pos);
        double dist = to.length();
        if (dist <= length) return v;
        V dir = to.unit();
        double away = -v.dot(dir);
        V kept = away > 0 ? v.add(dir.scale(away)) : v;
        return kept.add(dir.scale(Math.min(dist - length, 1.0) * 0.5));
    }

    /**
     * Whether a caught creature comes to the wearer (true) or the wearer goes to it ({@link Verb#CATCH}): it comes
     * when its body is smaller than the wearer's.
     */
    public static boolean comes(double creatureWidth, double creatureHeight, double wearerWidth, double wearerHeight) {
        return creatureWidth * creatureWidth * creatureHeight < wearerWidth * wearerWidth * wearerHeight;
    }
}
