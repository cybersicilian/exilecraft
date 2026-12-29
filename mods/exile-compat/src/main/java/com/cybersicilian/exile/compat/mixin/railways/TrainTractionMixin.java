package com.cybersicilian.exile.compat.mixin.railways;

import com.cybersicilian.exile.compat.travel.RailTraction;
import com.railwayteam.railways.mixin_interfaces.IHandcarTrain;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.Train;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Train.class, remap = false)
public abstract class TrainTractionMixin {
    @Shadow public int fuelTicks;
    @Shadow public List<Carriage> carriages;

    @Inject(method = "burnFuel", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$electricTraction(CallbackInfo ci) {
        // Spend prepaid reserves first. A normal burn decrements the final tick to zero.
        if (fuelTicks > 1 || ((IHandcarTrain) (Object) this).railways$isHandcar()) return;
        if (RailTraction.pay(carriages)) {
            fuelTicks = 1;
            ci.cancel();
        }
    }
}
