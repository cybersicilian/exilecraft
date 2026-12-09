package com.cybersicilian.exile_core.food.larder;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * A fermenting vessel from another mod that tells the cellar its recipe (#2731). Brewin' and Chewin's keg has it from
 * {@code KegFermentingMixin}, which already reads its {@code lastRecipeID}; the cellar's row shows that recipe's result.
 */
public interface LastFerment {
    /** The recipe the vessel is fermenting or last fermented, or null before its first batch. */
    @Nullable ResourceLocation exile$lastFerment();
}
