package com.cybersicilian.exile_core.mixin.storage;

import com.cybersicilian.exile_core.storage.StorageRules;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shulker boxes refuse placeable blocks from hoppers and item handlers (they already refuse other shulker boxes). */
@Mixin(ShulkerBoxBlockEntity.class)
abstract class ShulkerBoxItemsOnlyMixin {
    @Inject(method = "canPlaceItemThroughFace", at = @At("HEAD"), cancellable = true)
    private void exile$itemsOnly(int slot, ItemStack stack, @Nullable Direction side, CallbackInfoReturnable<Boolean> ci) {
        if (StorageRules.refuses((Container) (Object) this, stack)) ci.setReturnValue(false);
    }
}
