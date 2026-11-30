package com.cybersicilian.exile_legends.roads;

import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * What a peddler's cargo looks like as items: data/&lt;ns&gt;/legends/roads/*.json, each an object of Commons
 * commodity id to item id, merged across namespaces. A commodity with no item (or an item not in the pack) is
 * carried and sold between towns but never shown or dropped.
 */
public final class RoadGoods extends SimpleJsonResourceReloadListener {
    public static final RoadGoods INSTANCE = new RoadGoods();
    private volatile Map<String, ResourceLocation> items = Map.of();

    private RoadGoods() {
        super(new com.google.gson.Gson(), "legends/roads");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, ResourceLocation> next = new HashMap<>();
        files.values().forEach(json -> {
            if (!json.isJsonObject()) return;
            json.getAsJsonObject().entrySet().forEach(en -> {
                ResourceLocation id = ResourceLocation.tryParse(en.getValue().getAsString());
                if (id != null) next.put(en.getKey(), id);
            });
        });
        items = Map.copyOf(next);
    }

    public Optional<Item> item(String commodity) {
        ResourceLocation id = items.get(commodity);
        if (id == null) return Optional.empty();
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR ? Optional.empty() : Optional.of(item);
    }

    public Optional<String> commodity(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return items.entrySet().stream().filter(e -> e.getValue().equals(id)).map(Map.Entry::getKey).findFirst();
    }
}
