package com.cybersicilian.exile.compat.mixin.celestech;

import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Veto work only where the native controller already checks its stop. Never start or reset it. */
@Mixin(targets = {"com.crist.celestech.forja.ForjaBE",
        "com.crist.celestech.fabricador.FabricadorBE",
        "com.crist.celestech.supernova.CamaraSupernovaBE"}, remap = false)
abstract class ChargePanelVetoMixin implements FrameTelemetry.SignalConsumer {
    @ModifyExpressionValue(method = "parada()Z", at = @At(value = "INVOKE",
            target = "Lcom/crist/celestech/maquina/os/EstadoOs;parada(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z",
            remap = false), require = 1, allow = 1, remap = false)
    private boolean exile_compat$wireStop(boolean stopped) {
        return stopped || FrameTelemetry.nativeInhibited((BlockEntity) (Object) this);
    }
}
