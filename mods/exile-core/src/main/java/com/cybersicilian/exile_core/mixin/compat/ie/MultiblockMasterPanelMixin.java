package com.cybersicilian.exile_core.mixin.compat.ie;

import blusunrize.immersiveengineering.common.blocks.multiblocks.blockimpl.MultiblockBEHelperMaster;
import com.cybersicilian.exile_core.compat.ie.IePanels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Machine panels for Immersive Engineering's kept furnaces (#2588): at the head of every IE master's server tick, a
 * kept furnace's plate is read again now and then, and a furnace its panel holds (Run/Hold, the redstone rule) skips
 * IE's tick, stopping where it is with what it holds. Every other IE multiblock ticks as before. Applied only with IE
 * ({@code CompatMixinPlugin}); {@code require = 0} so a changed IE only loses the hold and the plate.
 */
@Mixin(value = MultiblockBEHelperMaster.class, remap = false)
abstract class MultiblockMasterPanelMixin {
    @Inject(method = "tickServer", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$panel(CallbackInfo ci) {
        if (IePanels.tick(((MultiblockBEHelperMaster<?>) (Object) this).getMasterBE())) ci.cancel();
    }
}
