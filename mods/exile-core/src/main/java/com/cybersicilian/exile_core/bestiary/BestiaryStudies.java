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

/**
 * How many times a player has studied each creature, the foods they have seen it like, and (Observation's Field Notes)
 * the biome they first saw it in, and the level of the last one they studied in the flesh (#242); kept through death.
 */
public final class BestiaryStudies implements INBTSerializable<CompoundTag> {
    private static final String FOODS = "foods", SEEN = "seen", LEVELS = "levels", LAST_DEATH = "last_death", DEATHS = "deaths";
    private final Map<ResourceLocation, Integer> counts = new HashMap<>();
    private final Map<ResourceLocation, Set<String>> foods = new HashMap<>();
    private final Map<ResourceLocation, String> seen = new HashMap<>();
    private final Map<ResourceLocation, Integer> levels = new HashMap<>();
    private LastIteration lastDeath = LastIteration.EMPTY;
    private final Map<ResourceLocation, LastIteration> deaths = new HashMap<>();

    public int count(ResourceLocation entity) {
        int total = 0;
        for (var id : BestiaryBook.studyPages(entity)) total += counts.getOrDefault(id, 0);
        return total;
    }

    /** Adds studies; returns the new count. */
    public int add(ResourceLocation entity, int n) {
        counts.merge(BestiaryBook.studyKey(entity), Math.max(0, n), Integer::sum);
        return count(entity);
    }

    public boolean knowsFood(ResourceLocation entity, String item) {
        for (var id : BestiaryBook.studyPages(entity)) if (foods.getOrDefault(id, Set.of()).contains(item)) return true;
        return false;
    }

    /** Notes a food it likes; false when it was known. */
    public boolean learnFood(ResourceLocation entity, String item) {
        return !knowsFood(entity, item) && foods.computeIfAbsent(BestiaryBook.studyKey(entity), k -> new HashSet<>()).add(item);
    }

    /** Field Notes: the biome id where it was first seen, or null. */
    public String seenIn(ResourceLocation entity) {
        for (var id : BestiaryBook.studyPages(entity)) if (seen.containsKey(id)) return seen.get(id);
        return null;
    }

    /** Notes where it was first seen; a later sighting changes nothing. */
    public void noteSeen(ResourceLocation entity, String biome) { if (seenIn(entity) == null) seen.put(BestiaryBook.studyKey(entity), biome); }

    /** The level of the last one studied in the flesh (a kill, a sketch), or 0 when none was. */
    public int level(ResourceLocation entity) {
        for (var id : BestiaryBook.studyPages(entity)) if (levels.containsKey(id)) return levels.get(id);
        return 0;
    }

    /** Notes the level of the one just studied; the page shows it over the species' usual level. */
    public void noteLevel(ResourceLocation entity, int level) { if (level > 0) levels.put(BestiaryBook.studyKey(entity), level); }

    /** What ended the player's last Iteration, or {@link LastIteration#EMPTY} if no creature did (#3243). */
    public LastIteration lastDeath() { return lastDeath; }

    /** Updates the most recent Iteration death record (#3243). */
    public void noteLastDeath(LastIteration rec) { lastDeath = rec == null ? LastIteration.EMPTY : rec; }

    /** The last time this creature ended an Iteration of the player, or {@link LastIteration#EMPTY} (#3243). */
    public LastIteration death(ResourceLocation entity) { return deaths.getOrDefault(entity, LastIteration.EMPTY); }

    /** Notes a death to this creature on its Bestiary page (#3243). */
    public void noteDeath(ResourceLocation entity, LastIteration rec) {
        if (rec != null && !rec.empty()) deaths.put(entity, rec);
    }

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
        CompoundTag where = new CompoundTag();
        seen.forEach((id, biome) -> where.putString(id.toString(), biome));
        tag.put(SEEN, where);
        CompoundTag lv = new CompoundTag();
        levels.forEach((id, n) -> lv.putInt(id.toString(), n));
        tag.put(LEVELS, lv);
        if (!lastDeath.empty()) tag.put(LAST_DEATH, lastDeath.write());
        if (!deaths.isEmpty()) {
            CompoundTag d = new CompoundTag();
            deaths.forEach((id, rec) -> { if (!rec.empty()) d.put(id.toString(), rec.write()); });
            tag.put(DEATHS, d);
        }
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        counts.clear();
        foods.clear();
        seen.clear();
        levels.clear();
        lastDeath = LastIteration.read(tag.getCompound(LAST_DEATH));
        deaths.clear();
        CompoundTag d = tag.getCompound(DEATHS);
        for (String key : d.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) noteDeath(id, LastIteration.read(d.getCompound(key)));
        }
        CompoundTag lv = tag.getCompound(LEVELS);
        for (String key : lv.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) levels.put(id, lv.getInt(key));
        }
        CompoundTag where = tag.getCompound(SEEN);
        for (String key : where.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) seen.put(id, where.getString(key));
        }
        CompoundTag eats = tag.getCompound(FOODS);
        for (String key : eats.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) eats.getList(key, Tag.TAG_STRING).forEach(i -> foods.computeIfAbsent(id, k -> new HashSet<>()).add(i.getAsString()));
        }
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && tag.getInt(key) > 0) counts.put(id, tag.getInt(key));
        }
    }
}
