package com.cybersicilian.exile_core.mixin.storage;

import com.cybersicilian.exile_core.storage.StorageRules;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The shulker box's slot overrides {@code mayPlace} without calling Slot's, so it gets the same check. */
@Mixin(ShulkerBoxSlot.class)
abstract class ShulkerBoxSlotItemsOnlyMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void exile$mayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> ci) {
        if (StorageRules.slotRefuses((Slot) (Object) this, stack)) ci.setReturnValue(false);
    }
}
