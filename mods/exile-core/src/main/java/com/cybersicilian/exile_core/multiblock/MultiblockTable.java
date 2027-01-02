package com.cybersicilian.exile_core.multiblock;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Every {@link MultiblockDefinition}, loaded from {@code data/<ns>/exile/multiblocks/*.json}; a bad file is logged and skipped. */
public final class MultiblockTable extends SimpleJsonResourceReloadListener {
    public static final MultiblockTable INSTANCE = new MultiblockTable();

    private volatile Map<ResourceLocation, MultiblockDefinition> definitions = Map.of();

    private MultiblockTable() { super(new Gson(), "exile/multiblocks"); }

    public Optional<MultiblockDefinition> get(ResourceLocation id) { return Optional.ofNullable(definitions.get(id)); }

    public Set<ResourceLocation> ids() { return definitions.keySet(); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, MultiblockDefinition> out = new LinkedHashMap<>();
        com.cybersicilian.exile_core.multiblock.form.FrameComponentTable.apply(rm, files);
        files.forEach((id, json) -> {
            try {
                var root = json.getAsJsonObject();
                if (root.has("requires_item") && !net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .containsKey(ResourceLocation.parse(root.get("requires_item").getAsString()))) return;
                out.put(id, MultiblockDefinition.parse(id, root));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad multiblock file {}: {}", id, ex.getMessage());
            }
        });
        com.cybersicilian.exile_core.multiblock.form.FramePlans.reload(rm, out);
        definitions = Collections.unmodifiableMap(out);
        ExileCore.LOGGER.info("Exile Core: {} multiblock definitions", out.size());
    }
}
