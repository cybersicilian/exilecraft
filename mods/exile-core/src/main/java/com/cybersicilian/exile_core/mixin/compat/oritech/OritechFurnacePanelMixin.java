package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.OritechPanelVeto;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "rearth.oritech.block.entity.processing.PoweredFurnaceBlockEntity", remap = false)
abstract class OritechFurnacePanelMixin implements com.cybersicilian.exile_core.multiblock.form.FrameTelemetry.SignalConsumer {
    @ModifyExpressionValue(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lrearth/oritech/block/entity/processing/PoweredFurnaceBlockEntity;isActive(Lnet/minecraft/world/level/block/state/BlockState;)Z", remap = false), require = 1, allow = 1)
    private boolean exile$panelVeto(boolean active) {
        return active && !OritechPanelVeto.disabled(false, (BlockEntity) (Object) this);
    }
}
