package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import java.util.HashSet;
import java.util.Set;

/** Per-player narrative event pacing. Keep the returned state with the player's story ledger. */
public final class EventBudget {
    private EventBudget() {}

    /** The season is a realm turn; day is an absolute world day, not a day within the season. */
    public record State(long lastDay, boolean lastLoud, int season, Set<PersonId> plotted) {
        public State { plotted = Set.copyOf(plotted); }
        public static State empty() { return new State(Long.MIN_VALUE, false, Integer.MIN_VALUE, Set.of()); }
    }

    /** A plot names its rival; other events leave rival null. Loud events require the next day to be quiet. */
    public static boolean may(State state, long day, int season, Tone tone, PersonId rival,
                              Pacing pacing, Tension tension) {
        if (day <= state.lastDay()) return false;
        if (state.lastLoud() && day - state.lastDay() == 1) return false;
        if (rival != null && season == state.season() && state.plotted().contains(rival)) return false;
        return pacing.may(tension, tone);
    }

    /** Record only after delivery succeeds; callers must check {@link #may} first. */
    public static State delivered(State state, long day, int season, Tone tone, PersonId rival,
                                  Pacing pacing, Tension tension) {
        if (!may(state, day, season, tone, rival, pacing, tension)) {
            throw new IllegalArgumentException("event exceeds budget or place is resting");
        }
        Set<PersonId> plotted = new HashSet<>(season == state.season() ? state.plotted() : Set.of());
        if (rival != null) plotted.add(rival);
        return new State(day, tone == Tone.TROUBLE || tone == Tone.THREAT, season, plotted);
    }
}
