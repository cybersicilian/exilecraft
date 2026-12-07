package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.alchemy.BasinBrews;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A recipe card in a heated basin brews by itself (#1082, {@link BasinBrews}). */
@Mixin(value = BasinBlockEntity.class, remap = false)
abstract class BasinBrewMixin {
    @Inject(method = "lazyTick", at = @At("TAIL"))
    private void exile$brew(CallbackInfo ci) {
        BasinBrews.lazyTick((BasinBlockEntity) (Object) this);
    }
}
