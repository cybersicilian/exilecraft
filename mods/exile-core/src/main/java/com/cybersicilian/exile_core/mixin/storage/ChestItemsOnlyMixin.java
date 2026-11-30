package com.cybersicilian.exile_core.mixin.storage;

import com.cybersicilian.exile_core.storage.StorageRules;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Chests (and trapped chests) refuse placeable blocks from hoppers, pipes and item handlers: vanilla's
 * {@code canPlaceItem} is Container's default {@code true}, so this adds an override. A double chest's
 * {@code CompoundContainer} asks its halves, so it follows too.
 */
@Mixin(ChestBlockEntity.class)
abstract class ChestItemsOnlyMixin implements Container {
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return !StorageRules.refuses((Container) (Object) this, stack);
    }
}
