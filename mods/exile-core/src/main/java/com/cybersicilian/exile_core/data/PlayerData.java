package com.cybersicilian.exile_core.data;

import com.cybersicilian.exile.rules.CalorieReserve;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.FoodConfig;
import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.Nutrients;
import com.cybersicilian.exile.rules.RulesConfig;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Stomach;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Rest;
import com.cybersicilian.exile_core.skills.ProgressNbt;
import com.cybersicilian.exile.rules.TrainingPace;
import com.cybersicilian.exile.rules.XpCarry;
import com.cybersicilian.exile.rules.XpMultiplier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Everything Exile Core keeps on a player: skills and character progress, calories, the stomach and the home score. */
public final class PlayerData implements INBTSerializable<CompoundTag> {
    public static final RulesConfig CFG = RulesConfig.DEFAULTS;

    private Progress progress = new Progress();
    private CalorieReserve calories = new CalorieReserve(CFG.maxCalories(), CFG.maxCalories() / 2.0);
    private Stomach stomach = new Stomach(CFG, FoodConfig.DEFAULTS, FoodTable.INSTANCE::dishKey);
    /** The score of the player's home (house.Houses keeps the house itself; this copy feeds the multiplier). */
    private double houseScore;
    // Temporary shelter is checked in the world. Never store it as the score of a claimed house.
    private double shelterScore;

    public boolean shelter(double score) {
        if (shelterScore == score) return false;
        shelterScore = score;
        return true;
    }
    /** Open main-inventory rows (exile-rules Inventory): always 1 in play (the backpack carries the rest); storage's InventoryLock reads it. */
    private int inventoryRows = com.cybersicilian.exile.rules.Inventory.START_ROWS;

    /** Skills, character level, perks, attributes, background, feats and firsts (exile-rules Progress). */
    public Progress progress() { return progress; }

    public long xp(Skill s) { return progress.xp(s); }

    public int level(Skill s) { return progress.level(s); }

    /** Skill the player last trained, for the XP bar (not saved). */
    public Skill lastTrained;

    // Short-lived burst allowance, reset along with fractional XP on login.
    final TrainingPace training = new TrainingPace();

    /** Each skill's XP below a whole point, for the next award (not saved: a relog loses under one point a skill). */
    private final XpCarry xpCarry = new XpCarry();

    public XpCarry xpCarry() { return xpCarry; }

    public CalorieReserve calories() { return calories; }

    public Stomach stomach() { return stomach; }

    /** Set by house.Houses whenever the player's home is scanned. */
    public void setHouseScore(double score) { houseScore = Math.max(0, score); }

    public double homeScore() { return Math.max(houseScore, shelterScore); }

    /** The home half as it counts: the house's own only while rested ({@link Rest}, #854). */
    public double homeMultiplier() { return Math.max(Rest.homeMultiplier(HomeScore.homeMultiplier(houseScore, CFG), rested),
            HomeScore.homeMultiplier(shelterScore, CFG)); }

    /** The morning of the last night slept in your own bed, or a Vigil day ({@link Rest}); saved. */
    private long lastRestDay = Rest.UNKNOWN;
    /** Whether the player is rested today; refreshed by house.Sleep, not saved. */
    private boolean rested = true;

    public long lastRestDay() { return lastRestDay; }

    public boolean rested() { return rested; }

    /** Rests the player on {@code day} (a night at home, a Vigil draught); returns whether rested changed. */
    public boolean restOn(long day) {
        lastRestDay = Rest.restOn(lastRestDay, day);
        return refreshRest(day);
    }

    /** Recomputes rested for {@code today}; returns whether it changed. */
    public boolean refreshRest(long today) {
        boolean now = Rest.rested(lastRestDay, today);
        boolean changed = now != rested;
        rested = now;
        return changed;
    }

    /** Grimy from dirty work until washed (body.Grime, #855); saved. */
    private boolean grimy;

    public boolean grimy() { return grimy; }

    public void setGrimy(boolean value) { grimy = value; }

    /** Bodily needs off (a Goety lich, #669): copied from body.Needs once a second; not saved. */
    private boolean needsOff;

    public boolean needsOff() { return needsOff; }

    public void setNeedsOff(boolean off) { needsOff = off; }

    /** The meals half; {@link XpMultiplier#NEUTRAL} while bodily needs are off. */
    public double mealsMultiplier() { return needsOff ? XpMultiplier.NEUTRAL : stomach.mealsMultiplier(); }

    public double multiplier() { return XpMultiplier.of(stomach.mealsMultiplier(), homeMultiplier(), needsOff, CFG); }

    /** Whether skill XP is stopped for want of calories (never while bodily needs are off). */
    public boolean starvedOfXp() { return calories.empty() && !needsOff; }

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
        tag.putDouble("house_score", houseScore);
        tag.putInt("inv_rows", inventoryRows);
        if (lastRestDay != Rest.UNKNOWN) tag.putLong("rest_day", lastRestDay);
        if (grimy) tag.putBoolean("grimy", true);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        progress = tag.contains("progress") ? ProgressNbt.read(tag.getCompound("progress")) : ProgressNbt.fromLegacyXp(tag.getCompound("xp"));
        com.cybersicilian.exile_core.skills.SkillTable.tree().seed(progress);
        calories = new CalorieReserve(CFG.maxCalories(), tag.contains("calories") ? tag.getDouble("calories") : CFG.maxCalories() / 2.0);
        stomach = new Stomach(CFG, FoodConfig.DEFAULTS, FoodTable.INSTANCE::dishKey);
        ListTag meals = tag.getList("stomach", Tag.TAG_COMPOUND);
        for (int i = 0; i < meals.size(); i++) {
            CompoundTag m = meals.getCompound(i);
            stomach.restore(new Stomach.Entry(m.getString("food"), m.getDouble("cal"),
                    new Nutrients(m.getDouble("c"), m.getDouble("p"), m.getDouble("f"), m.getDouble("v")),
                    FoodTier.byId(m.getString("t")).orElse(FoodTier.RAW)));
        }
        houseScore = tag.getDouble("house_score"); // the old per-room "rooms" list is dropped: homes are claimed at a bed now
        inventoryRows = tag.contains("inv_rows") ? com.cybersicilian.exile.rules.Inventory.clampRows(tag.getInt("inv_rows"))
                : com.cybersicilian.exile.rules.Inventory.START_ROWS;
        lastRestDay = tag.contains("rest_day") ? tag.getLong("rest_day") : Rest.UNKNOWN;
        grimy = tag.getBoolean("grimy");
    }

    public List<String> summaryLines() {
        List<String> out = new ArrayList<>();
        out.add(String.format("Calories %.0f / %d", calories.calories(), calories.max()));
        out.add(needsOff ? String.format("Undying: no bodily needs  Home x%.2f  =  x%.2f", homeMultiplier(), multiplier())
                : String.format("Meals x%.2f  Home x%.2f  =  x%.2f", mealsMultiplier(), homeMultiplier(), multiplier()));
        out.add(String.format("Character level %d  (%d level-up drafts waiting)", progress.characterLevel(),
                progress.draftsPending()));
        var tree = com.cybersicilian.exile_core.skills.SkillTable.tree();
        for (var sup : tree.superskills()) {
            if (sup.skills().stream().noneMatch(progress::discovered)) continue;   // unknown until something under it trains
            out.add(summary(new StringBuilder().append(mark(sup.skill())).append(':'), sup.skills()));
        }
        List<Skill> loose = tree.loose(List.of(Skill.values())).stream().filter(progress::discovered).toList();
        if (!loose.isEmpty()) out.add(summary(new StringBuilder("other:"), loose));
        return out;
    }

    private String summary(StringBuilder line, List<Skill> skills) {
        for (Skill s : skills) if (progress.discovered(s)) line.append(' ').append(mark(s));
        return line.toString();
    }

    private String mark(Skill s) { return s.id() + ' ' + level(s) + (progress.legendary(s) > 0 ? "*" : ""); }
}
