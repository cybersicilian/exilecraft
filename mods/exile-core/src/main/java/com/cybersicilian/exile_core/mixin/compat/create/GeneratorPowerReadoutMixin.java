package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.EnginePower;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Show the engine's energy per kilometre at the current speed below its shaft power. */
@Mixin(value = GeneratingKineticBlockEntity.class, remap = false)
abstract class GeneratorPowerReadoutMixin {
    @Inject(method = "addToGoggleTooltip", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$travelCost(List<Component> tooltip, boolean sneaking, CallbackInfoReturnable<Boolean> cir) {
        if (!IRotate.StressImpact.isEnabled()) return;
        GeneratingKineticBlockEntity self = (GeneratingKineticBlockEntity) (Object) this;
        double su = Math.abs((double) self.calculateAddedStressCapacity() * self.getGeneratedSpeed());
        if (EnginePower.addLines(tooltip, su)) cir.setReturnValue(true);
    }
}
