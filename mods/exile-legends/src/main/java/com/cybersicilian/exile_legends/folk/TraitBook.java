package com.cybersicilian.exile_legends.folk;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Everything traits.json holds: the traits, the pools likes are drawn from, and the names folk are given. The world
 * glue fills it from data on reload; tests build it by hand.
 */
public final class TraitBook {
    public static final TraitBook EMPTY = new TraitBook(List.of(), List.of(), List.of(), List.of(), List.of(), List.of());

    private final Map<String, Trait> traits = new LinkedHashMap<>();
    public final List<Likes.Material> materials;
    public final List<Likes.Food> foods;
    public final List<String> rooms;
    public final List<String> givenNames;
    public final List<String> familyNames;

    public TraitBook(List<Trait> traits, List<Likes.Material> materials, List<Likes.Food> foods, List<String> rooms,
                     List<String> givenNames, List<String> familyNames) {
        traits.forEach(t -> this.traits.put(t.id(), t));
        this.materials = List.copyOf(materials);
        this.foods = List.copyOf(foods);
        this.rooms = List.copyOf(rooms);
        this.givenNames = List.copyOf(givenNames);
        this.familyNames = List.copyOf(familyNames);
    }

    public Optional<Trait> get(String id) {
        return Optional.ofNullable(traits.get(id));
    }

    public List<Trait> all() {
        return List.copyOf(traits.values());
    }

    public Optional<Likes.Material> material(String tag) {
        return materials.stream().filter(m -> m.tag().equals(tag)).findFirst();
    }
}
