package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.names.PersonNamer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Everything traits.json holds (the traits and the pools likes are drawn from) and who names newcomers. The world
 * glue fills it from data on reload with Exile Core's peoples as the namer; tests build it by hand.
 */
public final class TraitBook {
    public static final TraitBook EMPTY = new TraitBook(List.of(), List.of(), List.of(), List.of(), (sex, r) -> Peoples.NAMELESS);

    private final Map<String, Trait> traits = new LinkedHashMap<>();
    public final List<Likes.Material> materials;
    public final List<Likes.Food> foods;
    public final List<String> rooms;
    /** Whole names for newcomers, by the sex they are drawn as. */
    public final PersonNamer names;

    public TraitBook(List<Trait> traits, List<Likes.Material> materials, List<Likes.Food> foods, List<String> rooms,
                     PersonNamer names) {
        traits.forEach(t -> this.traits.put(t.id(), t));
        this.materials = List.copyOf(materials);
        this.foods = List.copyOf(foods);
        this.rooms = List.copyOf(rooms);
        this.names = names;
    }

    /** The same traits and likes with another namer (a town's ring's townsfolk, #1542). */
    public TraitBook namedBy(PersonNamer other) {
        return new TraitBook(all(), materials, foods, rooms, other);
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
