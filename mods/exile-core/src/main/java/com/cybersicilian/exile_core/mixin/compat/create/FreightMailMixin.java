package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.RailFreight;
import com.simibubi.create.content.trains.station.GlobalStation;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GlobalStation.class, remap = false)
abstract class FreightMailMixin {
    @Inject(method = "runMailTransfer", at = @At("HEAD"), require = 1)
    private void exile$forward(CallbackInfo ci) {
        RailFreight.sort(ServerLifecycleHooks.getCurrentServer(), (GlobalStation) (Object) this);
    }
}
