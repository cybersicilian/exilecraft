package com.cybersicilian.exile_legends.calling;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * What a called maker makes: a relic with a name, a scene it depicts (a real Chronicle entry) and one verb trait.
 * No Minecraft types: entries come in as {@link Scene}s, the result goes out as a {@link Plan} the glue turns into
 * an item stack with the {@code exile_legends:relic} component.
 */
public final class RelicForge {
    /** A Chronicle entry a relic can depict: its id, its rendered line, its kind, whether it is major, its day. */
    public record Scene(long entryId, String line, String kind, boolean major, long day) {
    }

    /** The relic to make. {@code base} is an item id; {@code depicts} is a scene's line, or empty. */
    public record Plan(String name, String base, String trait, long entryId, String depicts) {
    }

    private RelicForge() {
    }

    /**
     * The scene to depict: a major entry if there is one, else any; among those, one of the five most recent
     * (newest first), picked at random so two relics of the same week differ.
     */
    public static Optional<Scene> scene(List<Scene> scenes, Random rng) {
        if (scenes.isEmpty()) return Optional.empty();
        boolean anyMajor = scenes.stream().anyMatch(Scene::major);
        List<Scene> pool = scenes.stream().filter(s -> !anyMajor || s.major())
                .sorted(Comparator.comparingLong(Scene::entryId).reversed()).limit(5).toList();
        return Optional.of(pool.get(rng.nextInt(pool.size())));
    }

    /** "The Ember Vow of Copper Ridge": a noun pattern from data, filled with the maker's town or name. */
    public static String name(List<String> patterns, String place, Random rng) {
        if (patterns.isEmpty()) return "The Relic of " + place;
        String p = patterns.get(rng.nextInt(patterns.size()));
        return p.replace("{place}", place);
    }

    public static Plan plan(List<CallingRules.TraitEntry> traits, List<String> namePatterns, String place,
                            List<Scene> scenes, Random rng) {
        List<CallingRules.TraitEntry> usable = traits.stream().filter(t -> !t.bases().isEmpty()).toList();
        CallingRules.TraitEntry trait = usable.isEmpty()
                ? new CallingRules.TraitEntry("remembrance", List.of("minecraft:compass"))
                : usable.get(rng.nextInt(usable.size()));
        String base = trait.bases().get(rng.nextInt(trait.bases().size()));
        Optional<Scene> scene = scene(scenes, rng);
        return new Plan(name(namePatterns, place, rng), base, trait.id(),
                scene.map(Scene::entryId).orElse(0L), scene.map(Scene::line).orElse(""));
    }
}
