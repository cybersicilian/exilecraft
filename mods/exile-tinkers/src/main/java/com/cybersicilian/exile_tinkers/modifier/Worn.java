package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/** Reads a modifier off the armour an entity wears: the shared test for armour verbs that act from events. */
public final class Worn {
    private Worn() {
    }

    /** How many worn armour pieces carry {@code modifier}. */
    public static int pieces(LivingEntity entity, ModifierId modifier) {
        int n = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && has(entity.getItemBySlot(slot), modifier)) n++;
        }
        return n;
    }

    public static boolean any(LivingEntity entity, ModifierId modifier) {
        return pieces(entity, modifier) > 0;
    }

    static boolean has(ItemStack stack, ModifierId modifier) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, modifier) > 0;
    }
}
