package com.cybersicilian.exile_core.tongue;

import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;

/**
 * The pack's tongues (docs/languages.md), from {@code data/<ns>/exile/tongues/<id>.json}: a tongue's id is its file's
 * name. Clients get the same files (ViewerTables), so each garbles what it hears in its own language's words. Whoever
 * is not in a tongue's {@code speakers} speaks the common one, which everyone knows.
 */
public final class Tongues extends SimpleJsonResourceReloadListener {
    public static final String FOLDER = "exile/tongues";
    public static final Tongues INSTANCE = new Tongues();

    private static volatile Map<String, Tongue> all = Map.of();
    private static volatile Map<String, Tongue> bySpeaker = Map.of();

    private Tongues() {
        super(new Gson(), FOLDER);
    }

    public static Map<String, Tongue> all() { return all; }

    public static Optional<Tongue> get(String id) { return Optional.ofNullable(all.get(id)); }

    /** The tongue this entity speaks; empty for the common one. */
    public static Optional<Tongue> of(Entity speaker) {
        return Optional.ofNullable(bySpeaker.get(BuiltInRegistries.ENTITY_TYPE.getKey(speaker.getType()).toString()));
    }

    /**
     * The tongues a species is born to (docs/languages.md § Born to it): those naming the species, then those naming its
     * people's culture. Everyone also speaks the common tongue, which is not a file.
     */
    public static List<Tongue> born(String species, String culture) {
        List<Tongue> own = all.values().stream().filter(t -> t.species().contains(species)).toList();
        List<Tongue> cultural = all.values().stream().filter(t -> !own.contains(t) && t.cultures().contains(culture)).toList();
        return java.util.stream.Stream.concat(own.stream(), cultural.stream()).toList();
    }

    /**
     * The tongue a speaker of one of the playable species uses among their own (a townsperson, a traveller): the first
     * they were born to. Empty for an entity with no species, for players, and for the common tongue's own.
     */
    public static Optional<Tongue> birth(Entity speaker) {
        if (!(speaker instanceof com.cybersicilian.exile_core.character.HasSpecies hs)
                || speaker instanceof net.minecraft.world.entity.player.Player) return Optional.empty();
        com.cybersicilian.exile.rules.character.Species s =
                com.cybersicilian.exile_core.character.CharacterTable.species().get(hs.species());
        return s == null ? Optional.empty() : born(s.id(), s.culture()).stream().findFirst();
    }

    /** The tongue of a people, by the id prejudice knows it by (a faction's). */
    public static Optional<Tongue> ofPeople(String people) {
        return people.isEmpty() ? Optional.empty() : all.values().stream().filter(t -> t.people().equals(people)).findFirst();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        load(files);
        ExileCore.LOGGER.info("Tongues: {}", all.keySet());
    }

    /** Also the client's, from the tables the server sends. */
    public void load(Map<ResourceLocation, JsonElement> files) {
        Map<String, Tongue> next = new TreeMap<>();
        files.forEach((id, json) -> {
            try {
                next.put(id.getPath(), Tongue.parse(id.getPath(), json.toString(), PeopleNames.peoples()));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad tongue {}: {}", id, ex.getMessage());
            }
        });
        Map<String, Tongue> speakers = new HashMap<>();
        for (Tongue t : next.values()) for (String s : t.speakers()) speakers.put(s, t);
        all = Map.copyOf(next);
        bySpeaker = Map.copyOf(speakers);
    }
}
