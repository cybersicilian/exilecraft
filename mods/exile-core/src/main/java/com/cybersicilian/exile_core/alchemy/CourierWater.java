package com.cybersicilian.exile_core.alchemy;

import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** The courier's tank load is water, not an item that can drop a free bucket.
 * Keep a refused refund in the existing hub save. Only a whole paid measure
 * enters a Carry. Old tank carries already represent one complete measure. */
final class CourierWater {
    static final int FULL = FluidType.BUCKET_VOLUME;
    private static final String HELD = "courier_water", WRONG = "courier_rejected_fluid";
    private static final String TRAVEL = "ApothecaryMeasure";

    private CourierWater() {}

    static int held(CompoundTag hub) { return Math.max(0, hub.getInt(HELD)); }
    static boolean ready(CompoundTag hub) { return held(hub) >= FULL; }

    private static void set(CompoundTag hub, int amount) {
        if (amount > 0) hub.putInt(HELD, amount);
        else hub.remove(HELD);
    }

    static boolean offers(CompoundTag hub, @Nullable IFluidHandler source) {
        int ask = FULL - held(hub);
        if (ask <= 0) return true;
        if (source == null || hub.contains(WRONG)) return false;
        var wanted = new FluidStack(Fluids.WATER, ask);
        var quote = source.drain(wanted, FluidAction.SIMULATE);
        return quote.getAmount() == ask && FluidStack.isSameFluidSameComponents(wanted, quote);
    }

    /** Take only the deficit. Recheck both kind and amount at execution. */
    static boolean reserve(CompoundTag hub, @Nullable IFluidHandler source, HolderLookup.Provider access) {
        if (!ready(hub)) {
            if (source == null || !offers(hub, source)) return false;
            var wanted = new FluidStack(Fluids.WATER, FULL - held(hub));
            var paid = source.drain(wanted.copy(), FluidAction.EXECUTE);
            if (paid.isEmpty()) return false;
            if (!FluidStack.isSameFluidSameComponents(wanted, paid) || paid.getAmount() != wanted.getAmount()) {
                var left = refund(source, paid);
                if (!left.isEmpty()) {
                    if (FluidStack.isSameFluidSameComponents(wanted, left) && left.getAmount() <= wanted.getAmount())
                        set(hub, held(hub) + left.getAmount());
                    else hub.put(WRONG, left.saveOptional(access));
                }
                return false;
            }
            set(hub, held(hub) + paid.getAmount());
        }
        set(hub, held(hub) - FULL);
        return true;
    }

    static void refused(CompoundTag hub, @Nullable IFluidHandler source) {
        var left = refund(source, new FluidStack(Fluids.WATER, FULL));
        set(hub, held(hub) + left.getAmount());
    }

    private static FluidStack refund(@Nullable IFluidHandler source, FluidStack paid) {
        if (source == null || paid.isEmpty()) return paid;
        int offer = Math.clamp((long) source.fill(paid.copy(), FluidAction.SIMULATE), 0, paid.getAmount());
        if (offer == 0) return paid;
        int accepted = Math.clamp((long) source.fill(paid.copyWithAmount(offer), FluidAction.EXECUTE), 0, offer);
        return accepted == paid.getAmount() ? FluidStack.EMPTY : paid.copyWithAmount(paid.getAmount() - accepted);
    }

    static boolean compatible(CompoundTag hub, @Nullable IFluidHandler tank, HolderLookup.Provider access) {
        if (tank == null || !hub.contains(WRONG)) return false;
        var denied = FluidStack.parseOptional(access, hub.getCompound(WRONG));
        if (denied.isEmpty()) return false;
        for (int i = 0; i < tank.getTanks(); i++)
            if (FluidStack.isSameFluidSameComponents(denied, tank.getFluidInTank(i))) return true;
        return false;
    }

    /** A handler that executed the wrong fluid never funds a brew. Try to
     * restore it to a compatible tank before requesting another withdrawal. */
    static boolean recover(CompoundTag hub, @Nullable IFluidHandler source, HolderLookup.Provider access) {
        if (!hub.contains(WRONG) || source == null) return false;
        var denied = FluidStack.parseOptional(access, hub.getCompound(WRONG));
        if (denied.isEmpty()) return false;
        var left = refund(source, denied);
        if (left.getAmount() == denied.getAmount()) return false;
        if (left.isEmpty()) hub.remove(WRONG);
        else hub.put(WRONG, left.saveOptional(access));
        return true;
    }

    static boolean rejected(CompoundTag hub) { return hub.contains(WRONG); }

    /** Never copy the shelf, courier item, destination or any player state. */
    @Nullable
    static CompoundTag pack(CompoundTag hub, boolean tankCarry) {
        var load = new CompoundTag();
        set(load, held(hub) + (tankCarry ? FULL : 0));
        if (hub.contains(WRONG)) load.put(WRONG, hub.getCompound(WRONG).copy());
        if (load.isEmpty()) return null;
        var item = new CompoundTag();
        item.put(TRAVEL, load);
        return item;
    }

    static void restore(CompoundTag data, CompoundTag item) {
        if (!item.contains(TRAVEL)) return;
        var load = item.getCompound(TRAVEL);
        var hub = data.getCompound(ApothecaryHub.TAG);
        set(hub, Math.min(FULL, held(load)));
        if (load.contains(WRONG)) hub.put(WRONG, load.getCompound(WRONG).copy());
        data.put(ApothecaryHub.TAG, hub);
    }
}
