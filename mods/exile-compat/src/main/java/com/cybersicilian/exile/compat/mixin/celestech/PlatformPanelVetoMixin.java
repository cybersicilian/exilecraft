package com.cybersicilian.exile.compat.mixin.celestech;

import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;

/** Pause powered crane assembly on its own clock. No access to fuel cooling, launch or flight. */
@Mixin(targets = {"com.crist.celestech.plataforma.PlataformaBE"}, remap = false)
abstract class PlatformPanelVetoMixin implements FrameTelemetry.SignalConsumer {
    @WrapOperation(method = "consumirMontaje()Z", at = @At(value = "INVOKE",
            target = "Lcom/crist/celestech/energia/AlmacenEnergia;consumir(I)Z",
            remap = false), require = 1, allow = 1, remap = false)
    private boolean exile_compat$assemblyDebit(@Coerce Object store, int amount, Operation<Boolean> pay) {
        return !FrameTelemetry.nativeInhibited((BlockEntity) (Object) this) && pay.call(store,amount);
    }
}
