package com.cybersicilian.exile_core.mixin.storage;

import com.cybersicilian.exile_core.storage.StorageRules;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Every other loot-style container in {@code #exile_core:items_only} (Farmer's Delight cabinets, mods' {@code #c:chests}
 * and {@code #c:barrels}) refuses placeable blocks from pipes, funnels and item handlers too, as chests and barrels do
 * ({@link ChestItemsOnlyMixin}; #167). Container's default {@code canPlaceItem} is {@code true}, so this adds an override
 * on the common base; a container that is not in the tag answers as before, and one that overrides it keeps its own.
 */
@Mixin(RandomizableContainerBlockEntity.class)
abstract class ContainerItemsOnlyMixin implements Container {
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return !StorageRules.refuses((Container) (Object) this, stack);
    }
}
