package com.cybersicilian.exile_tinkers.gunsmith;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * One gun mod's side of gunsmithing, a thin adapter in {@code compat/} registered only when that mod is loaded
 * ({@link Gunsmith#register}). The core path (plans, builds, the vise) never names a gun mod.
 */
public interface GunAdapter {
    /** Whether the stack is one of this mod's guns. */
    boolean handles(ItemStack gun);

    /**
     * The gun was just built (or rebuilt). A mod that reads per-stack numbers from the stack writes them here, from
     * {@link GunBuild#scale()} and the forms' {@link GunBuild#effects()}; one that asks at fire time (an event) need
     * not.
     */
    default void built(ItemStack gun, GunBuild build, HolderLookup.Provider registries) {
    }

    /**
     * Fills the gun's magazine at once, free, cancelling a reload under way (the Bandolier's kill, #494). Returns
     * whether any round went in; a mod without a magazine to fill returns false.
     */
    default boolean refill(LivingEntity shooter, ItemStack gun) {
        return false;
    }

    /**
     * The gun a round of this mod was fired from, or {@link ItemStack#EMPTY} when the entity is not one of its rounds
     * (gun perks scale a hit by the gun's perks, #609).
     */
    default ItemStack firedFrom(net.minecraft.world.entity.Entity round) {
        return ItemStack.EMPTY;
    }

    /**
     * The gun's perks were just seated or taken out ({@link GunPerks}). A mod that reads its numbers once from the
     * stack rewrites them here for the perks that change the gun itself (Turbocharger, Powerful Cooler on NTGL).
     */
    default void perksChanged(ItemStack gun, HolderLookup.Provider registries) {
    }
}
