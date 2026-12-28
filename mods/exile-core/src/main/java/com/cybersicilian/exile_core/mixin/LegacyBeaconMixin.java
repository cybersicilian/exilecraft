package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.level.block.BeaconBlock;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Leave old worlds intact and mineable, but never restart the vanilla beam, payment or effect loop. */
@Mixin(BeaconBlock.class)
abstract class LegacyBeaconMixin {
    @Inject(method = "getTicker", at = @At("HEAD"), cancellable = true)
    private void exile$dormant(CallbackInfoReturnable<BlockEntityTicker<?>> result) {
        result.setReturnValue(null);
    }
}
