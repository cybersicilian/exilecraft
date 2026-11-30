package com.matthewperiut.clay.upgrade.misc;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.upgrade.ISoldierUpgrade;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Glowstone dust: the soldier is drawn at full brightness. Cosmetic. */
public class SoldierGlowstoneUpgrade implements ISoldierUpgrade {
    public static final ResourceLocation IDENTIFIER = ClayMod.id("upgrades/soldier/glowstone_upgrade");

    @Override
    public ItemStack getUpgradeItem() {
        return new ItemStack(Items.GLOWSTONE_DUST);
    }

    @Override
    public ResourceLocation getUpgradeIdentifier() {
        return IDENTIFIER;
    }

    @Override
    public boolean shouldSyncToClient() {
        return true;
    }

    @Override
    public boolean canUpgrade(ItemStack stack, SoldierDollEntity soldier) {
        return !soldier.upgrades().contains(this) && stack.is(Items.GLOWSTONE_DUST);
    }

    @Override
    public void onAdd(SoldierDollEntity soldier) {
        if (soldier.level().isClientSide()) {
            soldier.setLightBlockUnaffected(true);
        }
    }

    @Override
    public void onRemove(SoldierDollEntity soldier) {
        if (soldier.level().isClientSide()) {
            soldier.setLightBlockUnaffected(false);
        }
    }

    @Override
    public void onLoad(SoldierDollEntity soldier) {
        onAdd(soldier);
    }
}
