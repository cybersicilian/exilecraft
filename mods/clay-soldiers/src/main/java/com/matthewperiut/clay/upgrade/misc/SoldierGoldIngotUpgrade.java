package com.matthewperiut.clay.upgrade.misc;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.upgrade.ISoldierUpgrade;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A gold ingot: carried and dropped on death; upstream left its effect ("revenge the king") unwritten. */
public class SoldierGoldIngotUpgrade implements ISoldierUpgrade {
    public static final ResourceLocation IDENTIFIER = ClayMod.id("upgrades/soldier/gold_ingot_upgrade");

    @Override
    public ItemStack getUpgradeItem() {
        return new ItemStack(Items.GOLD_INGOT);
    }

    @Override
    public ResourceLocation getUpgradeIdentifier() {
        return IDENTIFIER;
    }

    @Override
    public boolean canUpgrade(ItemStack stack, SoldierDollEntity soldier) {
        return stack.is(Items.GOLD_INGOT) && !soldier.upgrades().contains(this);
    }
}
