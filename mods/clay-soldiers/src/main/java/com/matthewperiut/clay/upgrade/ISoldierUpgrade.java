package com.matthewperiut.clay.upgrade;

import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;

/**
 * Something a soldier picks up from the ground and wears or wields. Each upgrade is a single shared instance
 * ({@link Upgrades}); per-soldier state lives in {@link UpgradeInstance}.
 */
public interface ISoldierUpgrade {
    /** The item that grants this upgrade, dropped again when the soldier dies. */
    ItemStack getUpgradeItem();

    ResourceLocation getUpgradeIdentifier();

    boolean canUpgrade(ItemStack stack, SoldierDollEntity soldier);

    /** True when clients need to know (rendering), so adds and removals are sent to tracking players. */
    default boolean shouldSyncToClient() {
        return false;
    }

    /** True when each soldier holding it needs its own {@link UpgradeInstance}. */
    default boolean needsCustomData() {
        return false;
    }

    default void onAdd(SoldierDollEntity soldier) {
    }

    default void onRemove(SoldierDollEntity soldier) {
    }

    /** After the upgrade was read back from NBT. */
    default void onLoad(SoldierDollEntity soldier) {
    }

    default void writeCustomNBTData(SoldierDollEntity soldier, CompoundTag tag) {
    }

    default void readCustomNBTData(SoldierDollEntity soldier, CompoundTag tag) {
    }

    /** The holder killed another soldier. */
    default void onKill(SoldierDollEntity dyingSoldier, SoldierDollEntity attacker) {
    }

    /** The holder died. */
    default void onDeath(DamageSource source, SoldierDollEntity soldier) {
    }

    /** The holder hit another soldier. */
    default void onAttack(SoldierDollEntity target, SoldierDollEntity attacker) {
    }

    /** The holder was hit by another soldier. */
    default void onHit(SoldierDollEntity attacker, SoldierDollEntity soldier) {
    }

    /** The upgrade this one needs; it is removed when that one is. */
    default ISoldierUpgrade dependsOn() {
        return null;
    }
}
