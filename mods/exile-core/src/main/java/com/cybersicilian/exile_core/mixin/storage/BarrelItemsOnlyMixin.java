package com.cybersicilian.exile_core.mixin.storage;

import com.cybersicilian.exile_core.storage.StorageRules;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Barrels refuse placeable blocks from hoppers, pipes and item handlers (see {@link ChestItemsOnlyMixin}). */
@Mixin(BarrelBlockEntity.class)
abstract class BarrelItemsOnlyMixin implements Container {
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return !StorageRules.refuses((Container) (Object) this, stack);
    }
}
