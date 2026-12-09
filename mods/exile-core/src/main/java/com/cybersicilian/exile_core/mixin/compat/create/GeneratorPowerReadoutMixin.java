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

/**
 * Every Create generator's goggle readout adds its power in watts, and its cost per kilometre while the reader travels
 * (#2607, {@link EnginePower}), under Create's "capacity provided" su figure. The su is Create's own: the capacity it
 * adds times its generated speed (Create's readout scales the theoretical speed to the generated one the same way).
 * Covers subclasses that keep the super call (Diesel Generators' engines, Simulated's portable engine, steam engines,
 * water wheels). Applied only with Create loaded; runs where the readout is built (the client).
 */
@Mixin(value = GeneratingKineticBlockEntity.class, remap = false)
abstract class GeneratorPowerReadoutMixin {
    @Inject(method = "addToGoggleTooltip", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$powerInWatts(List<Component> tooltip, boolean sneaking, CallbackInfoReturnable<Boolean> cir) {
        if (!IRotate.StressImpact.isEnabled()) return;
        GeneratingKineticBlockEntity self = (GeneratingKineticBlockEntity) (Object) this;
        double su = Math.abs((double) self.calculateAddedStressCapacity() * self.getGeneratedSpeed());
        if (EnginePower.addLines(tooltip, su)) cir.setReturnValue(true);
    }
}
