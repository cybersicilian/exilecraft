package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.FormedStress;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A formed machine's load on the kept kinetic block that drives it (#2600, {@link FormedStress}): the block's stress
 * impact is Create's own plus the load the machine set there. Applied only with Create loaded.
 */
@Mixin(value = KineticBlockEntity.class, remap = false)
abstract class FormedStressMixin {
    @Shadow protected float lastStressApplied;

    @Inject(method = "calculateStressApplied", at = @At("RETURN"), cancellable = true)
    private void exile$formedLoad(CallbackInfoReturnable<Float> cir) {
        KineticBlockEntity self = (KineticBlockEntity) (Object) this;
        float extra = FormedStress.at(self.getLevel(), self.getBlockPos());
        if (extra == 0) return;
        lastStressApplied = cir.getReturnValueF() + extra;
        cir.setReturnValue(lastStressApplied);
    }
}
