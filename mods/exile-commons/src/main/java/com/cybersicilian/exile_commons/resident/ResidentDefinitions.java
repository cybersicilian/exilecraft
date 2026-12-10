package com.cybersicilian.exile_commons.resident;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Needs;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Loads every {@code data/<namespace>/exile/townsfolk/*.json} on reload. A broken file is logged and skipped. */
public final class ResidentDefinitions extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    private static volatile Map<ResourceLocation, ResidentDefinition> definitions = Map.of();

    public ResidentDefinitions() {
        super(GSON, "exile/townsfolk");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, ResidentDefinition> loaded = new LinkedHashMap<>();
        files.forEach((id, json) -> ResidentDefinition.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(error -> ExileCommons.LOG.error("Resident {} is invalid: {}", id, error))
                .ifPresent(def -> loaded.put(id, def)));
        definitions = Map.copyOf(loaded);
        Map<String, com.cybersicilian.exile_commons.town.Affinities.Affinity> likes = new LinkedHashMap<>();
        loaded.forEach((id, def) -> {
            var a = new com.cybersicilian.exile_commons.town.Affinities.Affinity(
                    java.util.Set.copyOf(def.likes()), java.util.Set.copyOf(def.dislikes()));
            if (!a.isEmpty()) likes.put(id.toString(), a);
        });
        com.cybersicilian.exile_commons.town.Affinities.setSpecialists(likes);
        Needs.weightsOf = id -> {
            ResidentDefinition def = id == null ? null : definitions.get(ResourceLocation.tryParse(id));
            return def == null ? Needs.Weights.EVEN : def.needs();
        };
        ExileCommons.LOG.info("Loaded {} specialists", loaded.size());
    }

    /**
     * Stands {@code def} in under {@code id} beside the loaded residents until the returned handle runs, which puts the
     * loaded set back as it was: for GameTests whose run lacks such a resident (the bound ones are Exile Frontier's; #2917).
     */
    static Runnable standIn(ResourceLocation id, ResidentDefinition def) {
        Map<ResourceLocation, ResidentDefinition> before = definitions;
        Map<ResourceLocation, ResidentDefinition> with = new LinkedHashMap<>(before);
        with.put(id, def);
        definitions = Map.copyOf(with);
        return () -> definitions = before;
    }

    public static ResidentDefinition get(ResourceLocation id) {
        return definitions.get(id);
    }

    /** All residents, the ones that arrive first listed first. */
    public static List<Map.Entry<ResourceLocation, ResidentDefinition>> inArrivalOrder() {
        return definitions.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<ResourceLocation, ResidentDefinition> e) -> e.getValue().order())
                        .thenComparing(e -> e.getKey().toString()))
                .toList();
    }
}
