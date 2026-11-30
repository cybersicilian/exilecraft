package com.matthewperiut.clay.upgrade.armor;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.upgrade.AttributeUpgrades;
import com.matthewperiut.clay.upgrade.IDurable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Leather: a tiny chestplate, +3 armour, worn through after 20 hits taken. Wool needs it. */
public class SoldierLeatherUpgrade implements IDurable {
    public static final ResourceLocation IDENTIFIER = ClayMod.id("upgrades/soldier/leather_upgrade");
    private static final ResourceLocation MODIFIER = ClayMod.id("soldier_leather_upgrade");
    private static final short DURABILITY = 20;

    @Override
    public ItemStack getUpgradeItem() {
        return new ItemStack(Items.LEATHER);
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
        return stack.is(Items.LEATHER) && !soldier.upgrades().contains(this);
    }

    @Override
    public void onAdd(SoldierDollEntity soldier) {
        if (soldier.level().isClientSide()) {
            return;
        }
        soldier.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value());
        setDurability(soldier, DURABILITY);
        AttributeUpgrades.add(soldier, Attributes.ARMOR, MODIFIER, 3);
    }

    @Override
    public void onRemove(SoldierDollEntity soldier) {
        if (soldier.level().isClientSide()) {
            return;
        }
        soldier.playSound(SoundEvents.ITEM_BREAK);
        AttributeUpgrades.remove(soldier, Attributes.ARMOR, MODIFIER);
    }

    @Override
    public void onHit(SoldierDollEntity attacker, SoldierDollEntity soldier) {
        // Upstream wore down the attacker's leather here (and never called onHit); the wearer's is meant.
        wear(soldier);
    }
}
