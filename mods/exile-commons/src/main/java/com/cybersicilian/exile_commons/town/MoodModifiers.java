package com.cybersicilian.exile_commons.town;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ToDoubleBiFunction;

/**
 * Offsets other mods add to a townsperson's mood next to the five needs (Exile Legends: traits, memories, ties,
 * a shade in the streets). Each daily step sums them per person into {@link Needs#modifier}, clamped to
 * plus or minus {@link #MAX}, so no outside rule can outweigh the needs themselves.
 */
public final class MoodModifiers {
    public static final double MAX = 25;
    private static final List<ToDoubleBiFunction<Settlement, Townsperson>> MODIFIERS = new CopyOnWriteArrayList<>();

    private MoodModifiers() {
    }

    public static void register(ToDoubleBiFunction<Settlement, Townsperson> modifier) {
        MODIFIERS.add(modifier);
    }

    /** The clamped sum of every registered offset for one person (0 when none are registered). */
    public static double total(Settlement town, Townsperson person) {
        double sum = 0;
        for (ToDoubleBiFunction<Settlement, Townsperson> m : MODIFIERS) {
            sum += m.applyAsDouble(town, person);
        }
        return Math.max(-MAX, Math.min(MAX, sum));
    }
}
