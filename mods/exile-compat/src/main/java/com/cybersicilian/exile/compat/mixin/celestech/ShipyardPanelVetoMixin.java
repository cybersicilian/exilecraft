package com.cybersicilian.exile.compat.mixin.celestech;

import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pause active fabrication before its debit. Leave cooling, refunds and completed cargo alone. */
@Mixin(targets = {"com.crist.celestech.astillero.AstilleroBE"}, remap = false)
abstract class ShipyardPanelVetoMixin implements FrameTelemetry.SignalConsumer {
    // Both the button and a queued job enter here before any item or fluid withdrawal.
    @Inject(method = "empezar()V", at = @At("HEAD"), cancellable = true, require = 1, allow = 1, remap = false)
    private void exile_compat$holdStaging(CallbackInfo ci) {
        if (FrameTelemetry.nativeInhibited((BlockEntity) (Object) this)) ci.cancel();
    }

    @WrapOperation(method = "tickServidor()V", at = @At(value = "INVOKE",
            target = "Lcom/crist/celestech/energia/AlmacenEnergia;consumir(I)Z",
            remap = false), require = 1, allow = 1, remap = false)
    private boolean exile_compat$assemblyDebit(@Coerce Object store, int amount, Operation<Boolean> pay) {
        return !FrameTelemetry.nativeInhibited((BlockEntity) (Object) this) && pay.call(store,amount);
    }
}
