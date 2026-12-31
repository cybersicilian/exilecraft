package com.cybersicilian.exile_core.api;

import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Compile a programmed item sample once per scan. Empty means the caller keeps its own literal comparison.
 * Use only for selection. Inventory identity, stacking, price and recipe output still use concrete goods.
 */
@FunctionalInterface
public interface ItemSelectors {
    Optional<Predicate<ItemStack>> compile(Level level, ItemStack sample);
}
