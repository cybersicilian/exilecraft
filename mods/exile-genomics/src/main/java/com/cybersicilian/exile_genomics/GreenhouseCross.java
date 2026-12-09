package com.cybersicilian.exile_genomics;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * One cross the greenhouse's breeding hub runs (#2678, {@link GreenhouseBreeding}): the two parent lines picked (a seed
 * of each, genes and all), the two beds they stand in side by side, the step it is at, what the parents gave, and the
 * best line read from it. Saved in the formed greenhouse's data under {@link #TAG}; server side.
 */
public final class GreenhouseCross {
    /** The steps, in the board's order: each is the index of its chip ({@link CrossBoard}). */
    public enum Step { PLANT_A, PLANT_B, GROW, SEED, READ, REPLANT, STORE, DONE }

    static final String TAG = "crosses";

    final int id;
    final UUID picker;
    /** One seed of each parent line, as picked. */
    final ItemStack a, b;
    Step step = Step.PLANT_A;
    /** Where each parent stands (the crop's cell, over farmland); null until beds are chosen. */
    @Nullable BlockPos bedA, bedB;
    /** Game time both parents were in. */
    long plantedAt;
    /** What the parents gave when ripe, seeds first; less the best seed once read. */
    final List<ItemStack> harvest = new ArrayList<>();
    /** One seed of the best line read from the harvest. */
    ItemStack best = ItemStack.EMPTY;
    /** Why it waits (a key under {@code exile_core.hub.why.}); empty while it moves. */
    String why = "";

    GreenhouseCross(int id, UUID picker, ItemStack a, ItemStack b) {
        this.id = id;
        this.picker = picker;
        this.a = a.copyWithCount(1);
        this.b = b.copyWithCount(1);
    }

    public Step step() { return step; }

    @Nullable public BlockPos bedA() { return bedA; }

    @Nullable public BlockPos bedB() { return bedB; }

    public ItemStack best() { return best; }

    /** The species both parents are (a crop block's id). */
    String species() {
        return CropGenetics.seedGenome(a).map(g -> g.species()).orElse("");
    }

    CompoundTag save(HolderLookup.Provider reg) {
        CompoundTag t = new CompoundTag();
        t.putInt("id", id);
        t.putUUID("picker", picker);
        t.put("a", a.save(reg));
        t.put("b", b.save(reg));
        t.putString("step", step.name());
        if (bedA != null) t.putLong("bed_a", bedA.asLong());
        if (bedB != null) t.putLong("bed_b", bedB.asLong());
        t.putLong("planted_at", plantedAt);
        ListTag h = new ListTag();
        for (ItemStack s : harvest) if (!s.isEmpty()) h.add(s.save(reg));
        t.put("harvest", h);
        if (!best.isEmpty()) t.put("best", best.save(reg));
        t.putString("why", why);
        return t;
    }

    static GreenhouseCross load(CompoundTag t, HolderLookup.Provider reg) {
        GreenhouseCross c = new GreenhouseCross(t.getInt("id"), t.getUUID("picker"),
                ItemStack.parseOptional(reg, t.getCompound("a")), ItemStack.parseOptional(reg, t.getCompound("b")));
        try {
            c.step = Step.valueOf(t.getString("step"));
        } catch (IllegalArgumentException e) {
            c.step = Step.PLANT_A;
        }
        c.bedA = t.contains("bed_a") ? BlockPos.of(t.getLong("bed_a")) : null;
        c.bedB = t.contains("bed_b") ? BlockPos.of(t.getLong("bed_b")) : null;
        c.plantedAt = t.getLong("planted_at");
        for (Tag s : t.getList("harvest", Tag.TAG_COMPOUND)) c.harvest.add(ItemStack.parseOptional(reg, (CompoundTag) s));
        c.best = t.contains("best") ? ItemStack.parseOptional(reg, t.getCompound("best")) : ItemStack.EMPTY;
        c.why = t.getString("why");
        return c;
    }

    /** Every cross saved in {@code data}, in the order picked. */
    public static List<GreenhouseCross> all(CompoundTag data, HolderLookup.Provider reg) {
        List<GreenhouseCross> out = new ArrayList<>();
        for (Tag t : data.getList(TAG, Tag.TAG_COMPOUND)) out.add(load((CompoundTag) t, reg));
        return out;
    }

    static void saveAll(CompoundTag data, List<GreenhouseCross> crosses, HolderLookup.Provider reg) {
        ListTag list = new ListTag();
        for (GreenhouseCross c : crosses) list.add(c.save(reg));
        data.put(TAG, list);
    }
}
