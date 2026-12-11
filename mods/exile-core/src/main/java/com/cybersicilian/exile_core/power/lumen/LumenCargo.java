package com.cybersicilian.exile_core.power.lumen;

import com.cybersicilian.exile.rules.belt.Lumen;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * One thing a lumen carries (#2419): a tracked item stack or a fluid or gas parcel, never an item entity. It was
 * {@code from} blocks along the lumen on tick {@code since}; where it is now follows from the time ({@link Lumen#at}),
 * so the server sends it once and the client draws it moving with no further packets.
 */
public record LumenCargo(ItemStack item, FluidStack fluid, double from, long since) {
    public static LumenCargo ofItem(ItemStack stack, double at, long now) {
        return new LumenCargo(stack, FluidStack.EMPTY, at, now);
    }

    public static LumenCargo ofFluid(FluidStack stack, double at, long now) {
        return new LumenCargo(ItemStack.EMPTY, stack, at, now);
    }

    public boolean isItem() {
        return !item.isEmpty();
    }

    public double at(long now, double length, boolean reversed) {
        return Lumen.at(from, since, now, length, reversed);
    }

    /** The same cargo re-based to where it is now: on a reversal, or with what its end did not take. */
    LumenCargo rebase(double at, long now) {
        return new LumenCargo(item, fluid, at, now);
    }

    LumenCargo withItem(ItemStack rest) {
        return new LumenCargo(rest, FluidStack.EMPTY, from, since);
    }

    LumenCargo withFluid(FluidStack rest) {
        return new LumenCargo(ItemStack.EMPTY, rest, from, since);
    }

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        if (isItem()) t.put("Item", item.save(registries));
        else if (!fluid.isEmpty()) t.put("Fluid", fluid.save(registries));
        t.putDouble("From", from);
        t.putLong("Since", since);
        return t;
    }

    /** Null when the tag holds neither an item nor a fluid (an item or fluid since removed from the game). */
    static @Nullable LumenCargo load(CompoundTag t, HolderLookup.Provider registries) {
        ItemStack item = t.contains("Item") ? ItemStack.parseOptional(registries, t.getCompound("Item")) : ItemStack.EMPTY;
        FluidStack fluid = t.contains("Fluid") ? FluidStack.parseOptional(registries, t.getCompound("Fluid")) : FluidStack.EMPTY;
        if (item.isEmpty() && fluid.isEmpty()) return null;
        return new LumenCargo(item, item.isEmpty() ? fluid : FluidStack.EMPTY, t.getDouble("From"), t.getLong("Since"));
    }
}
