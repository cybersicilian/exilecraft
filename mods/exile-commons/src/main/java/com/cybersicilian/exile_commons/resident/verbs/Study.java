package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryBook;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Archivist's verb ({@code exile_commons:study}), a Study button: hold up a creature's drop and they write it up, a study of
 * that creature in your bestiary ({@link Bestiary#study}). A drop several creatures share fills the page with the
 * fewest studies. The drop is kept for the archive. Which creature drops what comes from each bestiary page's
 * {@code drops} loot table, read once per data load. In a town whose museum shows more than {@link #FREE_ABOVE}
 * species ({@code Settlement.prestige()}), one study a day per character is free: they copy the drop out and hand it
 * back (#1178).
 */
final class Study implements Verb {
    /** Museum prestige above which a character's first study of the day keeps its drop. */
    static final int FREE_ABOVE = 20;
    private Object loadedFrom;
    private Map<Item, List<ResourceLocation>> byDrop = Map.of();

    @Override
    public Component press(Context c) {
        Map<Item, List<ResourceLocation>> drops = index(c.level().getServer());
        ItemStack held = c.holding(s -> drops.containsKey(s.getItem()));
        if (held.isEmpty()) return Component.translatable("exile_commons.verb.study.bring");
        var studies = Bestiary.studies(c.player());
        ResourceLocation creature = drops.get(held.getItem()).stream().min(Comparator.comparingInt(studies::count)
                .thenComparing(ResourceLocation::toString)).orElseThrow();
        String freeKey = c.tally(true) + "#free";
        boolean free = c.town().settlement.prestige() > FREE_ABOVE && c.used(freeKey) == 0;
        if (!Bestiary.study(c.player(), creature, 1)) return Component.translatable("exile_commons.verb.study.bring");
        if (free) c.use(freeKey);
        else held.shrink(1);
        return Component.translatable(free ? "exile_commons.verb.study.free" : "exile_commons.verb.study.done",
                Bestiary.name(creature));
    }

    /** Item to the creatures whose drops table names it, rebuilt when the server's loot tables reload. */
    private Map<Item, List<ResourceLocation>> index(MinecraftServer server) {
        Object holder = server.reloadableRegistries();
        if (holder == loadedFrom) return byDrop;
        Map<Item, List<ResourceLocation>> out = new HashMap<>();
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        for (Map.Entry<ResourceLocation, BestiaryEntry> e : BestiaryBook.all().entrySet()) {
            ResourceLocation table = e.getValue().drops() == null ? null : ResourceLocation.tryParse(e.getValue().drops());
            if (table == null) continue;
            LootTable loot = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, table));
            if (loot == LootTable.EMPTY) continue;
            LootTable.DIRECT_CODEC.encodeStart(ops, loot).result()
                    .ifPresent(json -> items(json, item -> out.computeIfAbsent(item, k -> new ArrayList<>()).add(e.getKey())));
        }
        out.replaceAll((k, v) -> List.copyOf(v.stream().distinct().toList()));
        byDrop = out;
        loadedFrom = holder;
        return out;
    }

    /** Every item a loot table's JSON names (its item entries' {@code name}s). */
    private static void items(JsonElement json, java.util.function.Consumer<Item> found) {
        if (json.isJsonArray()) json.getAsJsonArray().forEach(j -> items(j, found));
        else if (json.isJsonObject()) {
            var o = json.getAsJsonObject();
            if (o.has("type") && o.has("name") && o.get("name").isJsonPrimitive()
                    && "minecraft:item".equals(o.get("type").getAsString())) {
                ResourceLocation id = ResourceLocation.tryParse(o.get("name").getAsString());
                Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
                if (item != Items.AIR) found.accept(item);
            }
            o.entrySet().forEach(e -> items(e.getValue(), found));
        }
    }
}
