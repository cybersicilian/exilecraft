package com.cybersicilian.exile_legends.dead;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** The town dead ({@link Departed}), saved with the overworld. */
public final class DeadData extends SavedData {
    private static final String NAME = "exile_legends_dead";

    public final Map<UUID, Departed> dead = new LinkedHashMap<>();

    public static DeadData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(DeadData::new, DeadData::load, null), NAME);
    }

    public List<Departed> ofTown(UUID town) {
        return dead.values().stream().filter(d -> d.town.equals(town)).toList();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Departed d : dead.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", d.id);
            t.putUUID("town", d.town);
            t.putString("name", d.name);
            t.putLong("died", d.diedDay);
            t.putString("how", d.how);
            t.putLong("buried", d.buriedDay);
            t.putBoolean("carved", d.carved);
            if (d.risen) t.putBoolean("risen", true);
            if (d.fellDay >= 0) t.putLong("fell", d.fellDay);
            t.putBoolean("shadeRecorded", d.shadeRecorded);
            t.putString("specialist", d.specialist);
            t.putString("trade", d.trade);
            t.putString("species", d.species);
            if (d.shade != null) t.putUUID("shade", d.shade);
            list.add(t);
        }
        tag.put("dead", list);
        return tag;
    }

    private static DeadData load(CompoundTag tag, HolderLookup.Provider registries) {
        DeadData data = new DeadData();
        for (Tag raw : tag.getList("dead", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            Departed d = new Departed(t.getUUID("id"), t.getUUID("town"), t.getString("name"), t.getLong("died"),
                    t.getString("how"));
            d.buriedDay = t.getLong("buried");
            d.carved = t.getBoolean("carved");
            d.risen = t.getBoolean("risen");
            if (t.contains("fell")) d.fellDay = t.getLong("fell");
            d.shadeRecorded = t.getBoolean("shadeRecorded");
            d.specialist = t.getString("specialist");
            d.trade = t.getString("trade");
            d.species = t.getString("species");
            d.shade = t.hasUUID("shade") ? t.getUUID("shade") : null;
            data.dead.put(d.id, d);
        }
        return data;
    }
}
