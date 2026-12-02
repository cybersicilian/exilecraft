package com.cybersicilian.exile.rules.story;

import java.util.List;

/**
 * One way a questline can end. {@code verb} is the deciding verb (the last objective's); a questline's endings each
 * have a different one. The deeds are what the world turn reads; the rewards are what the players get.
 */
public record Ending(String key, Verb verb, List<Objective> objectives, List<Deed> deeds, List<Reward> rewards) {
    public Ending {
        objectives = List.copyOf(objectives);
        deeds = List.copyOf(deeds);
        rewards = List.copyOf(rewards);
        if (objectives.isEmpty() || objectives.get(objectives.size() - 1).verb() != verb) {
            throw new IllegalArgumentException("an ending's verb is its last objective's: " + key);
        }
    }

    public static Ending of(String key, List<Objective> objectives, List<Deed> deeds, List<Reward> rewards) {
        return new Ending(key, objectives.get(objectives.size() - 1).verb(), objectives, deeds, rewards);
    }
}
