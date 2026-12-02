package org.thecelestialworkshop.celestisynth.common.registry;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;

public class CSItemTiers {
    /** Upstream's celestial tier: netherite's mining reach, more uses, repaired with a heated celestial core. */
    public static final Tier CELESTIAL = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2550, 9.0F, 4.0F, 15,
            () -> Ingredient.of(CSItems.CELESTIAL_CORE_HEATED.get()));
}
