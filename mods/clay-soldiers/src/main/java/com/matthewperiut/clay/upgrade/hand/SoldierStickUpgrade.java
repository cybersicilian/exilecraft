package com.matthewperiut.clay.upgrade.hand;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.upgrade.AttributeUpgrades;
import com.matthewperiut.clay.upgrade.IDurable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A stick: +2 attack damage, held in the hand, breaks after 20 hits. Flint needs it. */
public class SoldierStickUpgrade implements IDurable {
    public static final ResourceLocation IDENTIFIER = ClayMod.id("upgrades/soldier/stick_upgrade");
    private static final ResourceLocation MODIFIER = ClayMod.id("soldier_stick_upgrade");
    private static final short DURABILITY = 20;

    @Override
    public ItemStack getUpgradeItem() {
        return new ItemStack(Items.STICK);
    }

    @Override
    public ResourceLocation getUpgradeIdentifier() {
        return IDENTIFIER;
    }

    @Override
    public boolean canUpgrade(ItemStack stack, SoldierDollEntity soldier) {
        return !soldier.upgrades().contains(this) && stack.is(Items.STICK);
    }

    @Override
    public void onAdd(SoldierDollEntity soldier) {
        setDurability(soldier, DURABILITY);
        soldier.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
        AttributeUpgrades.add(soldier, Attributes.ATTACK_DAMAGE, MODIFIER, 2);
    }

    @Override
    public void onRemove(SoldierDollEntity soldier) {
        soldier.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        AttributeUpgrades.remove(soldier, Attributes.ATTACK_DAMAGE, MODIFIER);
        if (getDurability(soldier) <= 0) {
            soldier.playSound(SoundEvents.ITEM_BREAK);
        }
    }

    @Override
    public void onAttack(SoldierDollEntity target, SoldierDollEntity attacker) {
        wear(attacker);
    }
}
