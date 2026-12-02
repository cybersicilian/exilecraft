package com.cybersicilian.exile.rules.story;

import java.util.List;

/**
 * One step of a questline: its beat, its text key, and its stages in order, each a set of objectives met together.
 * Service undertakings ({@link Beat#SERVICE}) give a title as they are done.
 */
public record Undertaking(Beat beat, String key, List<Stage> stages, List<Reward> rewards) {
    public record Stage(List<Objective> objectives) {
        public Stage {
            objectives = List.copyOf(objectives);
        }
    }

    public Undertaking {
        stages = List.copyOf(stages);
        rewards = List.copyOf(rewards);
    }

    /** One stage per objective, in order. */
    public static Undertaking of(Beat beat, String key, List<Objective> steps, List<Reward> rewards) {
        return new Undertaking(beat, key, steps.stream().map(o -> new Stage(List.of(o))).toList(), rewards);
    }
}
