package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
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
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The wield table (design bible: Combat skills), from {@code data/<ns>/exile/wield/*.json}:
 * <pre>{ "minecraft:iron_sword": { "level": 15 }, "#c:tools/mace": { "level": 30 } }</pre>
 * An item id beats a tag; among tags the highest level wins.
 */
public final class WieldTable extends SimpleJsonResourceReloadListener {
    public static final WieldTable INSTANCE = new WieldTable();

    private final Map<ResourceLocation, Integer> byItem = new HashMap<>();
    private final List<Map.Entry<TagKey<Item>, Integer>> byTag = new ArrayList<>();

    private WieldTable() { super(new Gson(), "exile/wield"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        byItem.clear();
        byTag.clear();
        files.forEach((file, json) -> {
            try {
                for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                    int level = GsonHelper.getAsInt(e.getValue().getAsJsonObject(), "level");
                    if (e.getKey().startsWith("#")) {
                        byTag.add(Map.entry(TagKey.create(Registries.ITEM, ResourceLocation.parse(e.getKey().substring(1))), level));
                    } else {
                        byItem.put(ResourceLocation.parse(e.getKey()), level);
                    }
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad wield file {}: {}", file, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} wield items and {} tags", byItem.size(), byTag.size());
    }

    /** The table's handling rating for a stack; 0 when it has none. */
    public int level(ItemStack stack) {
        Integer direct = byItem.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (direct != null) return direct;
        int best = 0;
        for (Map.Entry<TagKey<Item>, Integer> t : byTag) if (stack.is(t.getKey())) best = Math.max(best, t.getValue());
        return best;
    }
}
