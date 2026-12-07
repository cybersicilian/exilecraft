package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_core.work.StepFiles;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The station-step files the economy's database runs its trades by (docs/crafting-stations.md § The step file, #2155):
 * each file as read, under {@code processes}, and under {@code items} the good each of their items and {@code #tags}
 * is in the economy (its commodity tag group), since the database knows goods, not items.
 */
final class EconomySteps {
    private static final String COMMODITY_TAGS = "#exile_commons:commodities/";

    private EconomySteps() {
    }

    /** Adds {@code processes} and {@code items} to an economy snapshot. */
    static void addTo(JsonObject snapshot) {
        JsonArray processes = new JsonArray();
        JsonObject items = new JsonObject();
        StepFiles.INSTANCE.all().values().forEach(file -> {
            processes.add(file);
            for (String stack : StepFiles.stacks(file)) good(stack).ifPresent(g -> items.addProperty(stack, g));
        });
        snapshot.add("processes", processes);
        snapshot.add("items", items);
    }

    /** The good an item id or {@code #tag} is: a commodity's own tag, or the commodity the item belongs to. */
    static Optional<String> good(String stack) {
        if (stack.startsWith(COMMODITY_TAGS)) return Optional.of(stack.substring(COMMODITY_TAGS.length()));
        if (stack.startsWith("#")) return Optional.empty();
        ResourceLocation id = ResourceLocation.tryParse(stack);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return Optional.empty();
        return EconomyData.commodityFor(new ItemStack(BuiltInRegistries.ITEM.get(id))).map(Commodity::id);
    }
}
