package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/**
 * The fur prefab's trait (#1363): fur-lined armour keeps its wearer warm in the cold. It works where vanilla's leather
 * does, through {@link LivingEntity#canFreeze} ({@code mixin/FurLinedFreezeMixin}): powder snow never freezes the
 * wearer, and Exile Core reads the same answer as "kept warm" ({@code WeatherHazards.warm}), so a whiteout's chill
 * builds no frost on them. One lined piece is enough, as with leather. The trait itself is data
 * ({@code tinkering/modifiers/fur_lined.json}, no modules).
 */
public final class FurLining {
    public static final ModifierId FUR_LINED = new ModifierId(ExileTinkers.id("fur_lined"));

    private FurLining() {
    }

    /** Whether any worn armour piece is fur-lined. */
    public static boolean wornBy(LivingEntity entity) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && lined(entity.getItemBySlot(slot))) return true;
        }
        return false;
    }

    public static boolean lined(ItemStack stack) {
        return stack.getItem() instanceof IModifiable && ModifierUtil.getModifierLevel(stack, FUR_LINED) > 0;
    }
}
