package com.cybersicilian.exile_core.data;

import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The furniture value table (design bible: Cosmetics and furniture), from {@code data/<ns>/exile/furniture/*.json}:
 * <pre>{ "#minecraft:beds": { "category": "bed", "value": 10, "room": "bedroom", "act": 0 } }</pre>
 * Handcrafted, Macaw's and Chisels &amp; Bits entries live in the pack's data, not here. A key {@code "<ns>:*"} is
 * every block of that namespace no row or tag names (Chipped's thousands of variants as decoration, #921).
 */
public final class FurnitureTable extends SimpleJsonResourceReloadListener {
    public static final FurnitureTable INSTANCE = new FurnitureTable();

    private final Map<ResourceLocation, FurnitureSpec> byBlock = new HashMap<>();
    private final List<Map.Entry<TagKey<Block>, FurnitureSpec>> byTag = new ArrayList<>();
    private final Map<String, FurnitureSpec> byNamespace = new HashMap<>();

    private FurnitureTable() { super(new Gson(), "exile/furniture"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) { load(files); }

    /** Fills the table: from the server's data, and on a remote client from {@code ViewerTables}. */
    public void load(Map<ResourceLocation, JsonElement> files) {
        byBlock.clear();
        byTag.clear();
        byNamespace.clear();
        files.forEach((file, json) -> {
            try {
                for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                    if (e.getKey().startsWith("_")) continue;
                    JsonObject o = e.getValue().getAsJsonObject();
                    FurnitureSpec spec = new FurnitureSpec(e.getKey(), o.get("category").getAsString(),
                            JsonTables.num(o, "value", 1), o.has("room") ? o.get("room").getAsString() : "any",
                            (int) JsonTables.num(o, "act", 0));
                    if (e.getKey().endsWith(":*")) {
                        byNamespace.put(e.getKey().substring(0, e.getKey().length() - 2), spec);
                    } else if (JsonTables.isTag(e.getKey())) {
                        byTag.add(Map.entry(TagKey.create(Registries.BLOCK, ResourceLocation.parse(e.getKey().substring(1))), spec));
                    } else {
                        byBlock.put(ResourceLocation.parse(e.getKey()), spec);
                    }
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad furniture file {}: {}", file, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} furniture blocks and {} tags", byBlock.size(), byTag.size());
    }

    /**
     * A row by its key alone, for things a block id does not name: a mounted hunt trophy is a vanilla banner or head
     * carrying a component, and scores as {@code exile_core:hunt_trophy} (#299).
     */
    public FurnitureSpec forKey(ResourceLocation key) {
        return byBlock.get(key);
    }

    public FurnitureSpec forBlock(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        FurnitureSpec s = byBlock.get(id);
        if (s != null) return s;
        for (Map.Entry<TagKey<Block>, FurnitureSpec> t : byTag) if (state.is(t.getKey())) return t.getValue();
        return byNamespace.isEmpty() ? null : byNamespace.get(id.getNamespace());
    }
}
