package com.cybersicilian.exile.rules.mushroom;

import com.cybersicilian.exile.rules.calendar.Season;

/**
 * When woodland mushrooms fruit (#1776): the mycelium drinks while it rains and flushes after, in its own season where
 * it stands. Out of season, or dried out, the caps die back and the mycelium waits. One look per random tick.
 * Draft numbers (rule 10).
 */
public final class Flush {
    /** How wet the mycelium can be; it dries a step at a time. */
    public static final int SOAKED = 3;
    /** The chance a look at wet mycelium in season, the rain over, puts up caps. */
    public static final double FRUITS = 0.5;
    /** The chance a dry look loses a step of wet, and that caps with nothing to drink go. */
    public static final double DRIES = 0.25, WILTS = 0.35;

    private Flush() {}

    public record State(int wet, boolean fruiting) {}

    /**
     * @param raining rain falls on this column now
     * @param roll    0 to 1, the look's luck
     */
    public static State next(State s, Species species, Season season, boolean raining, double roll) {
        boolean inSeason = species.fruitsIn(season);
        if (raining) return new State(SOAKED, s.fruiting() && inSeason);
        if (!inSeason) return new State(0, false);
        if (s.fruiting()) {
            if (s.wet() == 0) return new State(0, roll >= WILTS);
            return new State(roll < DRIES ? s.wet() - 1 : s.wet(), true);
        }
        if (s.wet() > 0 && roll < FRUITS) return new State(s.wet(), true);
        return new State(s.wet() > 0 && roll >= 1 - DRIES ? s.wet() - 1 : s.wet(), false);
    }
}
