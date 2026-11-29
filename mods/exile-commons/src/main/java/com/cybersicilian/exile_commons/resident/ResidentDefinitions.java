package com.cybersicilian.exile_commons.resident;

import com.cybersicilian.exile_commons.ExileCommons;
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
        ExileCommons.LOG.info("Loaded {} specialists", loaded.size());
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
