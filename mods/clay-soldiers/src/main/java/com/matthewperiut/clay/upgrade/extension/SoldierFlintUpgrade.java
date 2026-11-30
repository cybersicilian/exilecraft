package com.matthewperiut.clay.upgrade.extension;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.upgrade.AttributeUpgrades;
import com.matthewperiut.clay.upgrade.ISoldierUpgrade;
import com.matthewperiut.clay.upgrade.Upgrades;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Flint on the stick: +1 attack damage more. Lost with the stick. */
public class SoldierFlintUpgrade implements ISoldierUpgrade {
    public static final ResourceLocation IDENTIFIER = ClayMod.id("upgrades/soldier/flint_upgrade");
    private static final ResourceLocation MODIFIER = ClayMod.id("soldier_flint_upgrade");

    @Override
    public ItemStack getUpgradeItem() {
        return new ItemStack(Items.FLINT);
    }

    @Override
    public ResourceLocation getUpgradeIdentifier() {
        return IDENTIFIER;
    }

    @Override
    public boolean canUpgrade(ItemStack stack, SoldierDollEntity soldier) {
        return !soldier.upgrades().contains(this) && stack.is(Items.FLINT) && soldier.upgrades().contains(Upgrades.STICK);
    }

    @Override
    public void onAdd(SoldierDollEntity soldier) {
        soldier.playSound(SoundEvents.ANVIL_USE);
        AttributeUpgrades.add(soldier, Attributes.ATTACK_DAMAGE, MODIFIER, 1);
    }

    @Override
    public void onRemove(SoldierDollEntity soldier) {
        AttributeUpgrades.remove(soldier, Attributes.ATTACK_DAMAGE, MODIFIER);
    }

    @Override
    public ISoldierUpgrade dependsOn() {
        return Upgrades.STICK;
    }
}
