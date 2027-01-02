package com.cybersicilian.exile.compat.mixin.celestech;

import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Adds only a veto to the native processing check, at the controller position. */
@Mixin(targets = "com.crist.celestech.procesado.ProcesadoBE", remap = false)
public abstract class ProcessingPanelVetoMixin implements com.cybersicilian.exile_core.multiblock.form.FrameTelemetry.SignalConsumer {
    @ModifyExpressionValue(method = "procesar()V", at = @At(value = "INVOKE",
            target = "Lcom/crist/celestech/maquina/os/EstadoOs;parada(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z",
            remap = false), require = 1, allow = 1, remap = false)
    private boolean exile_compat$panelVeto(boolean nativeStop) {
        if (nativeStop) return true;
        var controller = (BlockEntity) (Object) this;
        var id = BuiltInRegistries.BLOCK.getKey(controller.getBlockState().getBlock()).toString();
        if (!id.equals("celestech:resonant_pulverizer") && !id.equals("celestech:magnetic_rolling_mill")
                && !id.equals("celestech:pem_electrolyzer") && !id.equals("celestech:plasma_arc_furnace")) return false;
        return FrameTelemetry.nativeInhibited(controller);
    }
}
