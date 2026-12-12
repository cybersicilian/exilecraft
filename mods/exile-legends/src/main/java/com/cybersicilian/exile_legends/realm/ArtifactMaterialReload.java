package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.artifact.ArtifactMaterial;
import com.cybersicilian.exile.rules.artifact.ArtifactMaterials;
import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Loads the pack's artifact material table from {@code data/<ns>/legends/artifacts/*.json} (#3288) and installs it
 * into {@link ArtifactMaterials#install(List)}. Base pack rows live in {@code exile_legends:materials}; any additional
 * datapack JSON files in the same folder merge cleanly on top by id so new pack materials reach generated artifacts
 * without Java code changes.
 */
public final class ArtifactMaterialReload extends SimpleJsonResourceReloadListener {
    public static final ArtifactMaterialReload INSTANCE = new ArtifactMaterialReload();

    private ArtifactMaterialReload() {
        super(new Gson(), "legends/artifacts");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Map.Entry<ResourceLocation, JsonElement>> sorted = new ArrayList<>(files.entrySet());
        sorted.sort(Comparator
                .<Map.Entry<ResourceLocation, JsonElement>, Boolean>comparing(
                        e -> !("exile_legends".equals(e.getKey().getNamespace()) && "materials".equals(e.getKey().getPath())))
                .thenComparing(e -> e.getKey().toString()));
        List<List<ArtifactMaterial>> tables = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : sorted) {
            try {
                tables.add(ArtifactMaterials.parse(entry.getValue().toString()));
            } catch (RuntimeException ex) {
                ExileLegends.LOG.warn("Ignoring invalid artifact material table {}: {}", entry.getKey(), ex.getMessage());
            }
        }
        List<ArtifactMaterial> merged = ArtifactMaterials.merge(tables);
        if (!merged.isEmpty()) {
            ArtifactMaterials.install(merged);
            ExileLegends.LOG.info("Loaded {} artifact materials from {} file(s)", merged.size(), tables.size());
        }
    }
}
