package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile_core.data.FoodTable;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * The food system's own player state (food tab: Food-variety hearts). Calories and the stomach stay in PlayerData;
 * cooking firsts live in the player's skill Progress. This holds every dish ever eaten, the table effects active from
 * dishes eaten (Skills and perks tab: dishes carry table effects; read through {@link TableEffects}) and the
 * starvation clock.
 */
public final class FoodState implements INBTSerializable<CompoundTag> {
    private final Map<String, FoodTier> eatenEver = new LinkedHashMap<>();
    private final Map<String, FoodTier> credited = new LinkedHashMap<>();
    /** Active table effects: effect id to the game tick it ends. */
    private final Map<String, Long> tableEffects = new LinkedHashMap<>();
    private long secondsStarving;

    /** Records a dish eaten and returns true for the first taste of a family. Raw food is not a dish and is not recorded. */
    public boolean recordEaten(String foodId, FoodTier tier) {
        return FoodTable.INSTANCE.families().taste(eatenEver, credited, foodId, tier);
    }

    public Map<String, FoodTier> eatenEver() { return eatenEver; }

    /** Records a table effect from a dish; a later end time replaces an earlier one. */
    public void addTableEffect(Cuisine.TableEffect effect) {
        tableEffects.merge(effect.effect(), effect.untilTick(), Math::max);
    }

    public boolean hasTableEffect(String id, long nowTick) {
        Long until = tableEffects.get(id);
        return until != null && until > nowTick;
    }

    /** The table effects still active at {@code nowTick}, dropping the ones that ended. */
    public Map<String, Long> activeTableEffects(long nowTick) {
        tableEffects.values().removeIf(until -> until <= nowTick);
        return tableEffects;
    }

    public double varietyHearts() { return Cuisine.varietyHearts(Cuisine.heartPoints(credited), ExileFood.CFG); }

    /** Counts a second at zero calories (or resets the clock); returns the seconds starving so far. */
    public long tickStarving(boolean empty) {
        secondsStarving = empty ? secondsStarving + 1 : 0;
        return secondsStarving;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        CompoundTag eaten = new CompoundTag();
        eatenEver.forEach((k, v) -> eaten.putString(k, v.id()));
        tag.put("eaten", eaten);
        CompoundTag paid = new CompoundTag();
        credited.forEach((k, v) -> paid.putString(k, v.id()));
        tag.put("credited", paid);
        CompoundTag effects = new CompoundTag();
        tableEffects.forEach(effects::putLong);
        tag.put("table_effects", effects);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        eatenEver.clear();
        CompoundTag eaten = tag.getCompound("eaten");
        for (String k : eaten.getAllKeys()) FoodTier.byId(eaten.getString(k)).ifPresent(t -> eatenEver.put(k, t));
        credited.clear();
        // Before families, each dish in the collection had already paid its full heart points.
        CompoundTag paid = tag.contains("credited", CompoundTag.TAG_COMPOUND) ? tag.getCompound("credited") : eaten;
        for (String k : paid.getAllKeys()) FoodTier.byId(paid.getString(k)).ifPresent(t -> credited.put(k, t));
        tableEffects.clear();
        CompoundTag effects = tag.getCompound("table_effects");
        for (String k : effects.getAllKeys()) tableEffects.put(k, effects.getLong(k));
    }
}
