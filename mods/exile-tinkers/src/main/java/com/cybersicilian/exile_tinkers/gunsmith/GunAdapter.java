package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile.rules.gunsmithing.GunStats;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

/**
 * One gun mod's side of gunsmithing, a thin adapter in {@code compat/} registered only when that mod is loaded
 * ({@link Gunsmith#register}). The core path (plans, builds, the vise) never names a gun mod.
 */
public interface GunAdapter {
    /** Whether the stack is one of this mod's guns. */
    boolean handles(ItemStack gun);

    /**
     * The gun was just built (or rebuilt) with these numbers. A mod that reads per-stack numbers from the stack
     * writes them here; one that asks at fire time (an event) need not.
     */
    default void built(ItemStack gun, GunStats.Scale scale, HolderLookup.Provider registries) {
    }
}
