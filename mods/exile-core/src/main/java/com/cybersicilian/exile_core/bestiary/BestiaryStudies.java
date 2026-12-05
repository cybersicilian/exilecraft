package com.cybersicilian.exile_core.bestiary;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** How many times a player has studied each creature, and the foods they have seen it like; kept through death. */
public final class BestiaryStudies implements INBTSerializable<CompoundTag> {
    private static final String FOODS = "foods";
    private final Map<ResourceLocation, Integer> counts = new HashMap<>();
    private final Map<ResourceLocation, Set<String>> foods = new HashMap<>();

    public int count(ResourceLocation entity) { return counts.getOrDefault(entity, 0); }

    /** Adds studies; returns the new count. */
    public int add(ResourceLocation entity, int n) { return counts.merge(entity, Math.max(0, n), Integer::sum); }

    public boolean knowsFood(ResourceLocation entity, String item) { return foods.getOrDefault(entity, Set.of()).contains(item); }

    /** Notes a food it likes; false when it was known. */
    public boolean learnFood(ResourceLocation entity, String item) { return foods.computeIfAbsent(entity, k -> new HashSet<>()).add(item); }

    public Map<ResourceLocation, Integer> all() { return Map.copyOf(counts); }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        counts.forEach((id, n) -> tag.putInt(id.toString(), n));
        CompoundTag eats = new CompoundTag();
        foods.forEach((id, items) -> {
            ListTag list = new ListTag();
            items.forEach(i -> list.add(StringTag.valueOf(i)));
            eats.put(id.toString(), list);
        });
        tag.put(FOODS, eats);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        counts.clear();
        foods.clear();
        CompoundTag eats = tag.getCompound(FOODS);
        for (String key : eats.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) eats.getList(key, Tag.TAG_STRING).forEach(i -> learnFood(id, i.getAsString()));
        }
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && tag.getInt(key) > 0) counts.put(id, tag.getInt(key));
        }
    }
}
