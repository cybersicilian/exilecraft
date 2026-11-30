package com.cybersicilian.exile_commons.commission;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Which commissions each town has paid out, so each brief pays once per town. */
public final class CommissionData extends SavedData {
    private static final String NAME = "exile_commons_commissions";
    private final Map<UUID, Set<String>> done = new HashMap<>();

    public static CommissionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CommissionData::new, CommissionData::load, null), NAME);
    }

    public boolean isDone(UUID town, ResourceLocation commission) {
        return done.getOrDefault(town, Set.of()).contains(commission.toString());
    }

    public void markDone(UUID town, ResourceLocation commission) {
        if (done.computeIfAbsent(town, t -> new HashSet<>()).add(commission.toString())) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        done.forEach((town, ids) -> {
            ListTag list = new ListTag();
            ids.forEach(id -> list.add(StringTag.valueOf(id)));
            tag.put(town.toString(), list);
        });
        return tag;
    }

    private static CommissionData load(CompoundTag tag, HolderLookup.Provider registries) {
        CommissionData data = new CommissionData();
        for (String key : tag.getAllKeys()) {
            Set<String> ids = new HashSet<>();
            for (Tag t : tag.getList(key, Tag.TAG_STRING)) ids.add(t.getAsString());
            data.done.put(UUID.fromString(key), ids);
        }
        return data;
    }
}
