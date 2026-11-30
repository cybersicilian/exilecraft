package com.cybersicilian.exile_core.world;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The water dry fields owe, per chunk, in mB (#475; the ledger of {@code Irrigation.drink}), saved with the level
 * ({@code data/exile_core_field_water.dat}). A chunk's watered crops add to it as they grow; each whole bucket owed
 * drinks one still water block near the crop that tipped it.
 */
public final class FieldWaterData extends SavedData {
    private static final String NAME = "exile_core_field_water";
    private static final Factory<FieldWaterData> FACTORY = new Factory<>(FieldWaterData::new, FieldWaterData::load);

    private final Map<Long, Integer> owed = new HashMap<>();

    public static FieldWaterData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** What the chunk's fields owe, mB. */
    public int owed(ChunkPos chunk) { return owed.getOrDefault(chunk.toLong(), 0); }

    public void setOwed(ChunkPos chunk, int mb) {
        Integer before = mb <= 0 ? owed.remove(chunk.toLong()) : owed.put(chunk.toLong(), mb);
        if (before == null ? mb > 0 : before != mb) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        owed.forEach((chunk, mb) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("c", chunk);
            e.putInt("mb", mb);
            list.add(e);
        });
        tag.put("owed", list);
        return tag;
    }

    private static FieldWaterData load(CompoundTag tag, HolderLookup.Provider registries) {
        FieldWaterData data = new FieldWaterData();
        for (Tag t : tag.getList("owed", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            if (e.getInt("mb") > 0) data.owed.put(e.getLong("c"), e.getInt("mb"));
        }
        return data;
    }
}
