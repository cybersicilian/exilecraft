package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.Drops;
import com.cybersicilian.exile.rules.bestiary.Drops.Drop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.loot.FieldFinds;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.loot.LootTable;

/** What a bestiary page's drops table holds, read from the server's loot tables ({@link Drops}) once per data load. */
public final class BestiaryDrops {
    private static Object loadedFrom;
    private static final Map<String, List<Drop>> READ = new HashMap<>();

    private BestiaryDrops() {}

    /** The items the table drops; empty for no table, an empty one or one that cannot be read. */
    static synchronized List<Drop> of(MinecraftServer server, String table) {
        Object holder = server.reloadableRegistries();
        if (holder != loadedFrom) {
            READ.clear();
            loadedFrom = holder;
        }
        return READ.computeIfAbsent(table, id -> read(server, id));
    }

    /** The same, kept nowhere. */
    public static List<Drop> read(MinecraftServer server, String table) {
        try {
            String json = json(server, table);
            return json.isEmpty() ? List.of() : FieldFinds.describe(table, Drops.read(json, nested -> json(server, nested)));
        } catch (RuntimeException unreadable) {   // an odd table costs its drops line, not the book
            ExileCore.LOGGER.warn("Bestiary: could not read drops table {}: {}", table, unreadable.getMessage());
            return List.of();
        }
    }

    private static String json(MinecraftServer server, String table) {
        ResourceLocation id = ResourceLocation.tryParse(table);
        if (table.isEmpty() || id == null) return "";
        LootTable loot = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        if (loot == LootTable.EMPTY) return "";
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        return LootTable.DIRECT_CODEC.encodeStart(ops, loot).result().map(JsonElement::toString).orElse("");
    }
}
