package com.cybersicilian.exile_core.mixin.compat.ie;

import blusunrize.immersiveengineering.common.blocks.metal.SampleDrillBlockEntity;
import com.cybersicilian.exile_core.compat.ie.IePanels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The machine panel of Immersive Engineering's sample drill (#2591): at the head of the drill's server tick its plate is
 * read again now and then, and a drill its panel holds (Run/Hold, the redstone rule) skips IE's tick, its core staying
 * where it is. Applied only with IE ({@code CompatMixinPlugin}); {@code require = 0} so a changed IE only loses the hold
 * and the plate.
 */
@Mixin(value = SampleDrillBlockEntity.class, remap = false)
abstract class SampleDrillPanelMixin {
    @Inject(method = "tickServer", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$panel(CallbackInfo ci) {
        if (IePanels.drillTick((SampleDrillBlockEntity) (Object) this)) ci.cancel();
    }
}
