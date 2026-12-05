package com.cybersicilian.exile_core.tongue;

import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.HashMap;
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
