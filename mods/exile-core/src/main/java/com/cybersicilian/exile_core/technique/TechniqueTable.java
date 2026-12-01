package com.cybersicilian.exile_core.technique;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Loads {@code data/<ns>/exile/techniques/*.json}; a technique's id is its file's ({@code ns:path}). */
public final class TechniqueTable extends SimpleJsonResourceReloadListener {
    public static final TechniqueTable INSTANCE = new TechniqueTable();

    private volatile Map<ResourceLocation, Technique> techniques = Map.of();

    private TechniqueTable() { super(new Gson(), "exile/techniques"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Technique> out = new HashMap<>();
        files.forEach((id, json) -> Technique.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> ExileCore.LOGGER.error("Bad technique {}: {}", id, err))
                .ifPresent(t -> out.put(id, t)));
        techniques = Map.copyOf(out);
        ExileCore.LOGGER.info("Techniques: {} loaded", out.size());
    }

    public static Optional<Technique> get(ResourceLocation id) {
        return Optional.ofNullable(INSTANCE.techniques.get(id));
    }

    public static Map<ResourceLocation, Technique> all() { return INSTANCE.techniques; }
}
