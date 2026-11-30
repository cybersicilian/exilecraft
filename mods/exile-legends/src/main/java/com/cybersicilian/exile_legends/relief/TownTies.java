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
 * other aid and lowered when a town's relief lapses unmet (#901). Migrants prefer friendly towns (Commons'
 * {@code Migration.ties} reads it); later readers: merchant circuits, road building. Keyed by settlement.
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

    /** Neglect: standing falls by {@code by} (it may go below 0). */
    public void lower(UUID a, UUID b, int by) {
        raise(a, b, -by);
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
