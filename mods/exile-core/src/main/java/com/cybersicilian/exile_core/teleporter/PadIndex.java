package com.cybersicilian.exile_core.teleporter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every keyed teleporter pad in one world (#2345), saved with that dimension: the pad's controller and the key set in
 * its socket ({@link TeleporterPad#keyOf}). A pad joins when a key is set and leaves when its key is taken or it
 * unforms; an entry whose pad is read loaded and gone is dropped where it is found. Pads pair only within one world,
 * so each dimension keeps its own index.
 */
final class PadIndex extends SavedData {
    static final String NAME = "exile_core_teleporter_pads";

    private final Map<BlockPos, String> keys = new LinkedHashMap<>();

    static PadIndex of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(PadIndex::new, PadIndex::load, null), NAME);
    }

    /** Sets the pad's key; a blank key takes it out of the index. */
    void put(BlockPos pad, String key) {
        if (key.isBlank()) {
            remove(pad);
            return;
        }
        if (!key.equals(keys.put(pad.immutable(), key))) setDirty();
    }

    void remove(BlockPos pad) {
        if (keys.remove(pad) != null) setDirty();
    }

    /** The other pads keyed {@code key}, the asking pad left out. */
    List<BlockPos> others(BlockPos pad, String key) {
        List<BlockPos> out = new ArrayList<>();
        if (key.isBlank()) return out;
        keys.forEach((at, k) -> {
            if (k.equals(key) && !at.equals(pad)) out.add(at);
        });
        return out;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        keys.forEach((at, key) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("at", at.asLong());
            t.putString("key", key);
            list.add(t);
        });
        tag.put("pads", list);
        return tag;
    }

    private static PadIndex load(CompoundTag tag, HolderLookup.Provider registries) {
        PadIndex index = new PadIndex();
        for (Tag e : tag.getList("pads", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            String key = t.getString("key");
            if (!key.isBlank()) index.keys.put(BlockPos.of(t.getLong("at")), key);
        }
        return index;
    }
}
