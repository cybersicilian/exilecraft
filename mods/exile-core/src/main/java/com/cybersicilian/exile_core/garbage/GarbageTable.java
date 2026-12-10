package com.cybersicilian.exile_core.garbage;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * What leaves garbage and where it goes, from {@code data/<ns>/exile/garbage/*.json}:
 * <pre>{ "sources": { "minecraft:mushroom_stew": { "garbage": 1 }, "#c:foods/soup": { "garbage": 1 } },
 *   "sinks":   { "exile_core:landfill": { "capacity": 256 },
 *                "exile_core:lined_landfill": { "capacity": 512, "lined": true },
 *                "exile_core:nullium_bin": { "lined": true, "unmakes": true } } }</pre>
 * A source row is an item or {@code #tag} and how many garbage items finishing it (eating, drinking) leaves. A sink
 * row is a block that takes garbage (and tailings, if {@code lined}) up to {@code capacity} items; one that
 * {@code unmakes} destroys what it takes instead, so it has no capacity and never fills (the Nullium bin, #1077).
 * Files merge.
 * Tailings are not rows here: crushing ore on Create's wheels leaves them as a recipe output (the pack's ore crushing
 * recipes in {@code datapacks/exile-progression/data/create/recipe/crushing}), shown where the recipe is looked up.
 */
public final class GarbageTable extends SimpleJsonResourceReloadListener {
    public static final GarbageTable INSTANCE = new GarbageTable();

    /** A sink block's capacity in items, whether it is lined (takes tailings too), and whether it unmakes what it takes. */
    public record Sink(int capacity, boolean lined, boolean unmakes) {}

    private volatile Map<ResourceLocation, Integer> byItem = Map.of();
    private volatile List<Map.Entry<TagKey<Item>, Integer>> byTag = List.of();
    private volatile Map<ResourceLocation, Sink> sinks = Map.of();

    private GarbageTable() { super(new Gson(), "exile/garbage"); }

    /** How many garbage items finishing this item leaves (0 for none). */
    public int garbageFor(ItemStack stack) {
        Integer n = byItem.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (n != null) return n;
        for (Map.Entry<TagKey<Item>, Integer> t : byTag) if (stack.is(t.getKey())) return t.getValue();
        return 0;
    }

    @Nullable
    public Sink sinkFor(Block block) { return sinks.get(BuiltInRegistries.BLOCK.getKey(block)); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Integer> items = new HashMap<>();
        Map<TagKey<Item>, Integer> tags = new HashMap<>();
        Map<ResourceLocation, Sink> out = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                if (root.has("sources")) {
                    for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "sources").entrySet()) {
                        int n = Math.max(0, GsonHelper.getAsInt(e.getValue().getAsJsonObject(), "garbage", 1));
                        if (e.getKey().startsWith("#")) {
                            tags.put(TagKey.create(Registries.ITEM, ResourceLocation.parse(e.getKey().substring(1))), n);
                        } else {
                            items.put(ResourceLocation.parse(e.getKey()), n);
                        }
                    }
                }
                if (root.has("sinks")) {
                    for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "sinks").entrySet()) {
                        JsonObject o = e.getValue().getAsJsonObject();
                        out.put(ResourceLocation.parse(e.getKey()),
                                new Sink(Math.max(0, GsonHelper.getAsInt(o, "capacity", 0)), GsonHelper.getAsBoolean(o, "lined", false),
                                        GsonHelper.getAsBoolean(o, "unmakes", false)));
                    }
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad garbage file {}: {}", file, ex.getMessage());
            }
        });
        byItem = Map.copyOf(items);
        byTag = List.copyOf(tags.entrySet());
        sinks = Map.copyOf(out);
        ExileCore.LOGGER.info("Exile Core: {} garbage sources, {} tags, {} sinks", byItem.size(), byTag.size(), sinks.size());
    }
}
