package io.github.stainlessstasis.manifold.research;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.stainlessstasis.manifold.Manifold;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Loads {@link Technology}s from {@code data/<ns>/technology/<id>.json}, keyed {@code <ns>:<id>}. MineTorio's own
 * tree ({@code data/minetorio/technology}, 190 of them) is skipped: with its research off its technologies stay data
 * for MineTorio alone, and the engine's tree is the pack's (docs/progression/families/factory-sim.md, #1145).
 */
public class ManifoldTechnologies extends SimpleJsonResourceReloadListener {
    public static final String PATH = "technology";
    /** Namespaces whose technology files are another mod's own tree, not the engine's. */
    public static final Set<String> SKIPPED = Set.of("minetorio");
    private static volatile Map<ResourceLocation, Technology> tree = Map.of();

    public ManifoldTechnologies() {
        super(new Gson(), PATH);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> files, @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        tree = parseAll(files);
        Manifold.LOGGER.info("Manifold loaded {} technologies", tree.size());
    }

    /** Parses every file outside {@link #SKIPPED}, sorted by {@code order} then id; a bad one is logged and skipped. */
    public static Map<ResourceLocation, Technology> parseAll(Map<ResourceLocation, JsonElement> files) {
        Map<ResourceLocation, Technology> parsed = new LinkedHashMap<>();
        files.entrySet().stream()
                .filter(e -> !SKIPPED.contains(e.getKey().getNamespace()))
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(ResourceLocation::toString)))
                .forEach(e -> {
                    DataResult<Technology> result = Technology.CODEC.parse(JsonOps.INSTANCE, e.getValue());
                    result.error().ifPresent(error -> Manifold.LOGGER.error("Skipping technology {}: {}", e.getKey(), error.message()));
                    if (result.error().isEmpty()) result.result().ifPresent(t -> parsed.put(e.getKey(), t));
                });
        Map<ResourceLocation, Technology> sorted = new LinkedHashMap<>();
        parsed.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<ResourceLocation, Technology> e) -> e.getValue().order()))
                .forEach(e -> sorted.put(e.getKey(), e.getValue()));
        return java.util.Collections.unmodifiableMap(sorted);
    }

    /** The technology with this id, or null. */
    public static @Nullable Technology get(ResourceLocation id) {
        return tree.get(id);
    }

    /**
     * Adds (or replaces) one technology until the next reload: for GameTests, which run without the pack's datapack,
     * and for an operator trying a technology out.
     */
    public static synchronized void define(ResourceLocation id, Technology technology) {
        Map<ResourceLocation, Technology> next = new LinkedHashMap<>(tree);
        next.put(id, technology);
        tree = java.util.Collections.unmodifiableMap(next);
    }

    /** Every technology, in list order. */
    public static Map<ResourceLocation, Technology> all() {
        return tree;
    }
}
