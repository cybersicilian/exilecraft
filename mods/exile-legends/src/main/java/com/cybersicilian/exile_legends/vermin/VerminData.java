package com.cybersicilian.exile_legends.vermin;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Herd pressure per 512-block region (kills of herd animals, decaying), saved with the overworld. */
public final class VerminData extends SavedData {
    private static final String NAME = "exile_legends_herds";
    private final Map<String, VerminRules.Herd> herds = new HashMap<>();

    public static VerminData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(VerminData::new, VerminData::load, null), NAME);
    }

    static String key(String dimension, int x, int z) {
        return dimension + "|" + VerminRules.region(x, z);
    }

    VerminRules.Herd herd(String dimension, int x, int z) {
        setDirty();
        return herds.computeIfAbsent(key(dimension, x, z), k -> new VerminRules.Herd());
    }

    VerminRules.Herd peek(String dimension, int x, int z) {
        return herds.get(key(dimension, x, z));
    }

    /** Drops regions that have calmed down, so the map stays small. Called once a day. */
    void prune(long day) {
        for (Iterator<VerminRules.Herd> it = herds.values().iterator(); it.hasNext(); ) {
            if (it.next().idle(day)) {
                it.remove();
                setDirty();
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        herds.forEach((k, h) -> {
            CompoundTag t = new CompoundTag();
            t.putString("k", k);
            t.putDouble("kills", h.kills);
            t.putLong("last", h.lastDay);
            t.putLong("until", h.hungryUntil);
            list.add(t);
        });
        tag.put("herds", list);
        return tag;
    }

    private static VerminData load(CompoundTag tag, HolderLookup.Provider registries) {
        VerminData d = new VerminData();
        for (Tag raw : tag.getList("herds", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            VerminRules.Herd h = new VerminRules.Herd();
            h.kills = t.getDouble("kills");
            h.lastDay = t.getLong("last");
            h.hungryUntil = t.getLong("until");
            d.herds.put(t.getString("k"), h);
        }
        return d;
    }
}
