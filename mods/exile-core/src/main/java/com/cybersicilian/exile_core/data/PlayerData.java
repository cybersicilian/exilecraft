package com.cybersicilian.exile_core.data;

import com.cybersicilian.exile.rules.CalorieReserve;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.Nutrients;
import com.cybersicilian.exile.rules.RulesConfig;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Stomach;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile_core.skills.ProgressNbt;
import com.cybersicilian.exile.rules.XpMultiplier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Everything Exile Core keeps on a player: skills and character progress, calories, the stomach and scanned rooms. */
public final class PlayerData implements INBTSerializable<CompoundTag> {
    public static final RulesConfig CFG = RulesConfig.DEFAULTS;
    private static final int MAX_ROOMS = 8;

    private Progress progress = new Progress();
    private CalorieReserve calories = new CalorieReserve(CFG.maxCalories(), CFG.maxCalories() / 2.0);
    private Stomach stomach = new Stomach(CFG);
    /** Scanned room scores keyed by the room's start position (BlockPos.asLong). */
    private final Map<Long, Double> rooms = new LinkedHashMap<>();
    private int frameTier;
    /** Open main-inventory rows (exile-rules Inventory): 1 at Act 0; storage's InventoryLock reads it. */
    private int inventoryRows = com.cybersicilian.exile.rules.Inventory.START_ROWS;

    /** Skills, character level, perks, attributes, background, feats and firsts (exile-rules Progress). */
    public Progress progress() { return progress; }

    public long xp(Skill s) { return progress.xp(s); }

    public int level(Skill s) { return progress.level(s); }

    /** Skill the player last trained, for the XP bar (not saved). */
    public Skill lastTrained;

    public CalorieReserve calories() { return calories; }

    public Stomach stomach() { return stomach; }

    public void recordRoom(long key, double score) {
        rooms.remove(key);
        rooms.put(key, score);
        while (rooms.size() > MAX_ROOMS) rooms.remove(rooms.keySet().iterator().next());
    }

    public double homeScore() { return HomeScore.homeScore(new ArrayList<>(rooms.values())); }

    public double homeMultiplier() { return HomeScore.homeMultiplier(homeScore(), CFG); }

    public double mealsMultiplier() { return stomach.mealsMultiplier(); }

    public double multiplier() { return XpMultiplier.of(mealsMultiplier(), homeMultiplier(), CFG); }

    public int frameTier() { return frameTier; }

    public void setFrameTier(int tier) {
        frameTier = Math.max(frameTier, tier);
        inventoryRows = Math.max(inventoryRows, com.cybersicilian.exile.rules.Inventory.mainRows(frameTier));
    }

    public int inventoryRows() { return inventoryRows; }

    /** Sets the open main rows directly (0 to 3); {@code /exile inventory rows} uses it for testing. */
    public void setInventoryRows(int rows) { inventoryRows = com.cybersicilian.exile.rules.Inventory.clampRows(rows); }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.put("progress", ProgressNbt.write(progress));
        tag.putDouble("calories", calories.calories());
        ListTag meals = new ListTag();
        for (Stomach.Entry e : stomach.entries()) {
            CompoundTag m = new CompoundTag();
            m.putString("food", e.foodId());
            m.putDouble("cal", e.calories());
            Nutrients n = e.nutrients();
            m.putDouble("c", n.carbs());
            m.putDouble("p", n.protein());
            m.putDouble("f", n.fat());
            m.putDouble("v", n.vitamins());
            m.putString("t", e.tier().id());
            meals.add(m);
        }
        tag.put("stomach", meals);
        ListTag roomList = new ListTag();
        rooms.forEach((k, v) -> {
            CompoundTag r = new CompoundTag();
            r.putLong("at", k);
            r.putDouble("score", v);
            roomList.add(r);
        });
        tag.put("rooms", roomList);
        tag.putInt("frame", frameTier);
        tag.putInt("inv_rows", inventoryRows);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        progress = tag.contains("progress") ? ProgressNbt.read(tag.getCompound("progress")) : ProgressNbt.fromLegacyXp(tag.getCompound("xp"));
        calories = new CalorieReserve(CFG.maxCalories(), tag.contains("calories") ? tag.getDouble("calories") : CFG.maxCalories() / 2.0);
        stomach = new Stomach(CFG);
        ListTag meals = tag.getList("stomach", Tag.TAG_COMPOUND);
        for (int i = 0; i < meals.size(); i++) {
            CompoundTag m = meals.getCompound(i);
            stomach.restore(new Stomach.Entry(m.getString("food"), m.getDouble("cal"),
                    new Nutrients(m.getDouble("c"), m.getDouble("p"), m.getDouble("f"), m.getDouble("v")),
                    FoodTier.byId(m.getString("t")).orElse(FoodTier.RAW)));
        }
        rooms.clear();
        ListTag roomList = tag.getList("rooms", Tag.TAG_COMPOUND);
        for (int i = 0; i < roomList.size(); i++) {
            CompoundTag r = roomList.getCompound(i);
            rooms.put(r.getLong("at"), r.getDouble("score"));
        }
        frameTier = tag.getInt("frame");
        inventoryRows = tag.contains("inv_rows") ? com.cybersicilian.exile.rules.Inventory.clampRows(tag.getInt("inv_rows"))
                : com.cybersicilian.exile.rules.Inventory.START_ROWS;
    }

    public List<String> summaryLines() {
        List<String> out = new ArrayList<>();
        out.add(String.format("Calories %.0f / %d", calories.calories(), calories.max()));
        out.add(String.format("Meals x%.2f  Home x%.2f  =  x%.2f", mealsMultiplier(), homeMultiplier(), multiplier()));
        out.add(String.format("Character level %d  (%d perk points, %d attribute picks, %d feats free)",
                progress.characterLevel(), progress.perkPointsFree(), progress.attributePicksFree(), progress.featsFree()));
        for (Skill.Area a : Skill.Area.values()) {
            StringBuilder line = new StringBuilder(a.id()).append(":");
            for (Skill s : a.skills()) {
                line.append(' ').append(s.id()).append(' ').append(level(s));
                if (progress.legendary(s) > 0) line.append('*');
            }
            out.add(line.toString());
        }
        return out;
    }
}
