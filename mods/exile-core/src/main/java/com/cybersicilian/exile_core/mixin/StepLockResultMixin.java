package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.progress.StepLocks;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A crafting grid's result held by the core route ({@link StepLocks}) can't be taken until its step is open.
 * ResultSlot inherits mayPickup from Slot without overriding it, so the hook sits on Slot and acts on result slots only.
 */
@Mixin(Slot.class)
abstract class StepLockResultMixin {
    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void exile$stepLock(Player player, CallbackInfoReturnable<Boolean> cir) {
        Slot self = (Slot) (Object) this;
        if (self instanceof ResultSlot && !StepLocks.mayTake(player, self.getItem())) cir.setReturnValue(false);
    }
}
