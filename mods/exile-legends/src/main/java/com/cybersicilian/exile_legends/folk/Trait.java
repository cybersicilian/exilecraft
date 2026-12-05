package com.cybersicilian.exile_legends.folk;

import java.util.Map;
import java.util.Set;

/**
 * A trait from data/&lt;ns&gt;/legends/traits.json. No Minecraft types.
 *
 * @param id        e.g. "frugal"
 * @param weights   shifts to Commons' need weights, by need name ("food", "home", "work", "safety", "community")
 * @param room      a room type id this trait likes ("" for none); the first such trait sets the liked room
 * @param material  an item tag this trait likes ("" for none), e.g. "c:ingots/copper"
 * @param blackMood what they do in a black mood: "refuse", "sulk", "quarrel", or one said a day before:
 *                  "walk_out", "come_to_blows", "drink" ("" leaves it to the next trait)
 * @param warmth    how readily they make ties, -1 to 1 (gregarious is warm, solitary is cold)
 * @param clashes   trait ids they fall out with: two such people at the same work become rivals
 */
public record Trait(String id, Map<String, Double> weights, String room, String material, String blackMood,
                    double warmth, Set<String> clashes) {
    public Trait {
        weights = Map.copyOf(weights);
        clashes = Set.copyOf(clashes);
        room = room == null ? "" : room;
        material = material == null ? "" : material;
        blackMood = blackMood == null ? "" : blackMood;
        warmth = Math.max(-1, Math.min(1, warmth));
    }
}
