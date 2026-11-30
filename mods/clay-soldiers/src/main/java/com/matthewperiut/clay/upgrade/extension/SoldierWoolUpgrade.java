package com.matthewperiut.clay.upgrade.extension;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.upgrade.AttributeUpgrades;
import com.matthewperiut.clay.upgrade.ISoldierUpgrade;
import com.matthewperiut.clay.upgrade.Upgrades;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Wool padding under the leather: +2 armour more. Lost with the leather. */
public class SoldierWoolUpgrade implements ISoldierUpgrade {
    public static final ResourceLocation IDENTIFIER = ClayMod.id("upgrades/soldier/wool_upgrade");
    private static final ResourceLocation MODIFIER = ClayMod.id("soldier_wool_upgrade");

    @Override
    public ItemStack getUpgradeItem() {
        return new ItemStack(Items.WHITE_WOOL);
    }

    @Override
    public ResourceLocation getUpgradeIdentifier() {
        return IDENTIFIER;
    }

    @Override
    public boolean canUpgrade(ItemStack stack, SoldierDollEntity soldier) {
        return stack.is(ItemTags.WOOL) && soldier.upgrades().contains(Upgrades.LEATHER) && !soldier.upgrades().contains(this);
    }

    @Override
    public ISoldierUpgrade dependsOn() {
        return Upgrades.LEATHER;
    }

    @Override
    public boolean shouldSyncToClient() {
        return true;
    }

    @Override
    public void onAdd(SoldierDollEntity soldier) {
        if (soldier.level().isClientSide()) {
            return;
        }
        soldier.playSound(SoundEvents.WOOL_PLACE);
        AttributeUpgrades.add(soldier, Attributes.ARMOR, MODIFIER, 2);
    }

    @Override
    public void onRemove(SoldierDollEntity soldier) {
        if (!soldier.level().isClientSide()) {
            AttributeUpgrades.remove(soldier, Attributes.ARMOR, MODIFIER);
        }
    }
}
