package com.cybersicilian.exile_core.mixin.compat.superbwarfare;

import com.cybersicilian.exile_core.compat.superbwarfare.RelayInput;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.block.entity.ChargingStationBlockEntity", remap = false)
abstract class RelayAutomationMixin {
    @Inject(method = "canPlaceItemThroughFace", at = @At("RETURN"), cancellable = true, require = 1)
    private void exile_core$battery(int slot, ItemStack stack, Direction side, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && slot == 0 && !RelayInput.accepts(stack)) result.setReturnValue(false);
    }
}
