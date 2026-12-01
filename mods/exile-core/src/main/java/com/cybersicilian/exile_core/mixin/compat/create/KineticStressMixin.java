package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.CreateBreaks;
import com.cybersicilian.exile_core.compat.FlickerSettle;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create's kinetic block entities, server side only ({@link CreateBreaks} answers false on the client). Applied only
 * with Create loaded.
 * <ul>
 *   <li>Overclock (#1274): an overclocked block's stress impact is twice Create's. Covers every machine that uses
 *       {@code KineticBlockEntity}'s own {@code calculateStressApplied} (or calls it); an override that skips it is not
 *       doubled.</li>
 *   <li>Kick Start (#1280): while its network is kicked, a member hears the network's capacity as at least its stress,
 *       so it isn't overstressed. The capacity is what it saves and sends, so the client agrees.</li>
 *   <li>Jiggle the Handle (#1280): {@link FlickerSettle} clears the flicker tally.</li>
 * </ul>
 */
@Mixin(value = KineticBlockEntity.class, remap = false)
abstract class KineticStressMixin implements FlickerSettle {
    @Shadow protected float lastStressApplied;
    @Shadow private int flickerTally;

    @Inject(method = "calculateStressApplied", at = @At("RETURN"), cancellable = true)
    private void exile$overclock(CallbackInfoReturnable<Float> cir) {
        KineticBlockEntity self = (KineticBlockEntity) (Object) this;
        if (!CreateBreaks.overclocked(self.getLevel(), self.getBlockPos())) return;
        lastStressApplied = cir.getReturnValueF() * 2;
        cir.setReturnValue(lastStressApplied);
    }

    @Inject(method = "updateFromNetwork", at = @At("HEAD"), cancellable = true)
    private void exile$kickStart(float maxStress, float currentStress, int networkSize, CallbackInfo ci) {
        KineticBlockEntity self = (KineticBlockEntity) (Object) this;
        if (maxStress >= currentStress || !CreateBreaks.kicked(self.getLevel(), self.network)) return;
        ci.cancel();
        self.updateFromNetwork(currentStress, currentStress, networkSize);
    }

    @Override
    public void exile$settleFlicker() { flickerTally = 0; }
}
