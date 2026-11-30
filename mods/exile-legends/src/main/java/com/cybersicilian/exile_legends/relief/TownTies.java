package com.cybersicilian.exile_legends.relief;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * How two towns stand toward each other (#511): one number per pair, the same both ways, raised when one sends the
 * other aid. Later readers: refugees preferring friendly towns, merchant circuits, road building. Keyed by settlement.
 */
public final class TownTies extends SavedData {
    private static final String NAME = "exile_legends_town_ties";
    private final Map<String, Integer> standing = new HashMap<>();

    public static TownTies get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(TownTies::new, TownTies::load, null), NAME);
    }

    private static String key(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    public int standing(UUID a, UUID b) {
        return standing.getOrDefault(key(a, b), 0);
    }

    public void raise(UUID a, UUID b, int by) {
        standing.merge(key(a, b), by, Integer::sum);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        standing.forEach(tag::putInt);
        return tag;
    }

    private static TownTies load(CompoundTag tag, HolderLookup.Provider registries) {
        TownTies t = new TownTies();
        for (String k : tag.getAllKeys()) t.standing.put(k, tag.getInt(k));
        return t;
    }
}
