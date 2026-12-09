package com.cybersicilian.exile.rules.story;

import java.util.List;

/**
 * One step of a questline: its beat, its text key, and its stages in order, each a set of objectives met together.
 * Service undertakings ({@link Beat#SERVICE}) give a title as they are done. {@code choice} is a choice made inside a
 * storyline, before its last (an order line's authored beat, its crisis's endings when beats follow it, #2111): two or
 * more endings by different verbs, one of which is taken once the stages are done. Empty for a plain step.
 */
public record Undertaking(Beat beat, String key, List<Stage> stages, List<Reward> rewards, List<Ending> choice) {
    public record Stage(List<Objective> objectives) {
        public Stage {
            objectives = List.copyOf(objectives);
        }
    }

    public Undertaking {
        stages = List.copyOf(stages);
        rewards = List.copyOf(rewards);
        choice = List.copyOf(choice);
    }

    /** A step with no choice of its own. */
    public Undertaking(Beat beat, String key, List<Stage> stages, List<Reward> rewards) {
        this(beat, key, stages, rewards, List.of());
    }

    /** One stage per objective, in order. */
    public static Undertaking of(Beat beat, String key, List<Objective> steps, List<Reward> rewards) {
        return new Undertaking(beat, key, steps.stream().map(o -> new Stage(List.of(o))).toList(), rewards);
    }

    /** The same step ending in this choice. */
    public Undertaking choosing(List<Ending> endings) {
        return new Undertaking(beat, key, stages, rewards, endings);
    }
}
