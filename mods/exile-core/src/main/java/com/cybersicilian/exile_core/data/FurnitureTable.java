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
import net.minecraft.world.level.block.state.properties.Property;

/**
 * The furniture value table (design bible: Cosmetics and furniture), from {@code data/<ns>/exile/furniture/*.json}:
 * <pre>{ "#minecraft:beds": { "category": "bed", "value": 10, "room": "bedroom", "act": 0 } }</pre>
 * Handcrafted, Macaw's and Chisels &amp; Bits entries live in the pack's data, not here. A key {@code "<ns>:*"} is
 * every block of that namespace no row or tag names (Chipped's thousands of variants as decoration, #921). A key
 * {@code "<ns>:<block>[prop=value,...]"} scores that block only in those states, ahead of its plain row (a display
 * case holding a storied item, a carved memorial; #175).
 */
public final class FurnitureTable extends SimpleJsonResourceReloadListener {
    public static final FurnitureTable INSTANCE = new FurnitureTable();

    private final Map<ResourceLocation, FurnitureSpec> byBlock = new HashMap<>();
    private final Map<ResourceLocation, List<Map.Entry<Map<String, String>, FurnitureSpec>>> byState = new HashMap<>();
    private final List<Map.Entry<TagKey<Block>, FurnitureSpec>> byTag = new ArrayList<>();
    private final Map<String, FurnitureSpec> byNamespace = new HashMap<>();

    /** Each state's row as first looked up: a room scan asks for every cell, and a miss walks every tag. */
    private final Map<BlockState, java.util.Optional<FurnitureSpec>> found = new java.util.concurrent.ConcurrentHashMap<>();

    private FurnitureTable() { super(new Gson(), "exile/furniture"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) { load(files); }

    /** Fills the table: from the server's data, and on a remote client from {@code ViewerTables}. */
    public void load(Map<ResourceLocation, JsonElement> files) {
        byBlock.clear();
        byState.clear();
        byTag.clear();
        byNamespace.clear();
        found.clear();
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
                    } else if (e.getKey().endsWith("]") && e.getKey().indexOf('[') > 0) {
                        String key = e.getKey();
                        int open = key.indexOf('[');
                        Map<String, String> props = new HashMap<>();
                        for (String pair : key.substring(open + 1, key.length() - 1).split(",")) {
                            String[] kv = pair.split("=", 2);
                            if (kv.length == 2) props.put(kv[0].trim(), kv[1].trim());
                        }
                        byState.computeIfAbsent(ResourceLocation.parse(key.substring(0, open)), k -> new ArrayList<>())
                                .add(Map.entry(Map.copyOf(props), spec));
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
        found.clear();
        ExileCore.LOGGER.info("Exile Core: {} furniture blocks and {} tags", byBlock.size(), byTag.size());
    }

    /**
     * A row by its key alone, for things a block id does not name: a mounted hunt trophy is a vanilla banner or head
     * carrying a component, and scores as {@code exile_core:hunt_trophy} (#299).
     */
    public FurnitureSpec forKey(ResourceLocation key) {
        return byBlock.get(key);
    }

    /** Block tags were bound anew (they are after this table loads): look every state up again. */
    public void tagsChanged() { found.clear(); }

    public FurnitureSpec forBlock(BlockState state) {
        return found.computeIfAbsent(state, s -> java.util.Optional.ofNullable(lookUp(s))).orElse(null);
    }

    private FurnitureSpec lookUp(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        List<Map.Entry<Map<String, String>, FurnitureSpec>> states = byState.get(id);
        if (states != null) for (Map.Entry<Map<String, String>, FurnitureSpec> e : states) if (matches(state, e.getKey())) return e.getValue();
        FurnitureSpec s = byBlock.get(id);
        if (s != null) return s;
        for (Map.Entry<TagKey<Block>, FurnitureSpec> t : byTag) if (state.is(t.getKey())) return t.getValue();
        return byNamespace.isEmpty() ? null : byNamespace.get(id.getNamespace());
    }

    /**
     * The highest-valued state row some state of the block can reach (a carved memorial, a case holding a storied
     * item), or null when no state row names it: what an item's tooltip shows beside the plain row (#2935).
     */
    public FurnitureSpec bestState(Block block) {
        List<Map.Entry<Map<String, String>, FurnitureSpec>> states = byState.get(BuiltInRegistries.BLOCK.getKey(block));
        if (states == null) return null;
        FurnitureSpec best = null;
        for (Map.Entry<Map<String, String>, FurnitureSpec> e : states) {
            if (reachable(block, e.getKey()) && (best == null || e.getValue().value() > best.value())) best = e.getValue();
        }
        return best;
    }

    /** True when the block has every named property and each named value is one it can take. */
    private static boolean reachable(Block block, Map<String, String> props) {
        for (Map.Entry<String, String> p : props.entrySet()) {
            Property<?> prop = block.getStateDefinition().getProperty(p.getKey());
            if (prop == null || prop.getValue(p.getValue()).isEmpty()) return false;
        }
        return true;
    }

    /** True when every named property of the state reads the given value; an unknown property never matches. */
    private static boolean matches(BlockState state, Map<String, String> props) {
        for (Map.Entry<String, String> p : props.entrySet()) {
            Property<?> prop = state.getBlock().getStateDefinition().getProperty(p.getKey());
            if (prop == null || !p.getValue().equals(name(state, prop))) return false;
        }
        return true;
    }

    private static <T extends Comparable<T>> String name(BlockState state, Property<T> prop) {
        return prop.getName(state.getValue(prop));
    }
}
