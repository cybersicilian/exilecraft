package com.cybersicilian.exile_core.mixin.storage;

import com.cybersicilian.exile_core.storage.StorageRules;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Menus refuse items for locked inventory rows and placeable blocks for items-only containers. Clicks, shift-clicks
 * ({@code moveItemStackTo} checks {@code mayPlace} for empty slots) and drag-splitting all go through here.
 */
@Mixin(Slot.class)
abstract class SlotItemsOnlyMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void exile$mayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> ci) {
        if (StorageRules.slotRefuses((Slot) (Object) this, stack)) ci.setReturnValue(false);
    }
}
