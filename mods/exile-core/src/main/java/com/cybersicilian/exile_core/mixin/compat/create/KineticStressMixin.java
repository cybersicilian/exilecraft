package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.CreateBreaks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Overclock (#1274): an overclocked kinetic block's stress impact is twice Create's. Covers every machine that uses
 * {@code KineticBlockEntity}'s own {@code calculateStressApplied} (or calls it); an override that skips it is not
 * doubled. Server side only ({@link CreateBreaks#overclocked} is false on the client). Applied only with Create loaded.
 */
@Mixin(value = KineticBlockEntity.class, remap = false)
abstract class KineticStressMixin {
    @Shadow protected float lastStressApplied;

    @Inject(method = "calculateStressApplied", at = @At("RETURN"), cancellable = true)
    private void exile$overclock(CallbackInfoReturnable<Float> cir) {
        KineticBlockEntity self = (KineticBlockEntity) (Object) this;
        if (!CreateBreaks.overclocked(self.getLevel(), self.getBlockPos())) return;
        lastStressApplied = cir.getReturnValueF() * 2;
        cir.setReturnValue(lastStressApplied);
    }
}
