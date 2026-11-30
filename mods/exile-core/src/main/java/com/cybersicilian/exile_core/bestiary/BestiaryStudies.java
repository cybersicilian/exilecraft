package com.cybersicilian.exile_core.bestiary;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** How many times a player has studied each creature (a kill or a sketch is one study); kept through death. */
public final class BestiaryStudies implements INBTSerializable<CompoundTag> {
    private final Map<ResourceLocation, Integer> counts = new HashMap<>();

    public int count(ResourceLocation entity) { return counts.getOrDefault(entity, 0); }

    /** Adds studies; returns the new count. */
    public int add(ResourceLocation entity, int n) { return counts.merge(entity, Math.max(0, n), Integer::sum); }

    public Map<ResourceLocation, Integer> all() { return Map.copyOf(counts); }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        counts.forEach((id, n) -> tag.putInt(id.toString(), n));
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        counts.clear();
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && tag.getInt(key) > 0) counts.put(id, tag.getInt(key));
        }
    }
}
