package com.cybersicilian.exile_core.mixin.compat.inventory;

import com.cybersicilian.exile_core.storage.StorageRules;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skip inactive grid cells and closed rows before Mouse Tweaks chooses a drag target or a scroll source. */
@Pseudo
@Mixin(targets = "yalter.mousetweaks.handlers.GuiContainerHandler", remap = false)
abstract class MouseSlotMixin {
    @Inject(method = "isIgnored", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void exile$skipClosed(Slot slot, CallbackInfoReturnable<Boolean> ci) {
        if (slot != null && (!slot.isActive() || StorageRules.lockedRow(slot))) ci.setReturnValue(true);
    }
}
