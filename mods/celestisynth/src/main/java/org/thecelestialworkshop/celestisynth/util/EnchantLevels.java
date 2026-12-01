package org.thecelestialworkshop.celestisynth.util;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Enchantments are data-driven in 1.21; these read a stack's level by key from its own enchantment
 * component, so callers need no registry access.
 */
public final class EnchantLevels {
    private EnchantLevels() {
    }

    public static int level(ItemStack stack, ResourceKey<Enchantment> key) {
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : stack.getTagEnchantments().entrySet()) {
            if (entry.getKey().is(key)) return entry.getIntValue();
        }
        return 0;
    }

    /** Sharpness's flat bonus against any target, as 1.20's {@code getDamageBonus(stack, MobType.UNDEFINED)} gave it. */
    public static float sharpnessBonus(ItemStack stack) {
        int sharpness = level(stack, Enchantments.SHARPNESS);
        return sharpness > 0 ? 0.5F * sharpness + 0.5F : 0;
    }
}
