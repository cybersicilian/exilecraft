package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve node discovery and setup. Gate the existing no-target exit before work and spending. */
@Pseudo
@Mixin(targets = {"rearth.oritech.block.entity.interaction.DeepDrillEntity"}, remap = false)
abstract class OritechDrillPanelMixin implements FrameTelemetry.SignalConsumer {
    @ModifyExpressionValue(method = "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lrearth/oritech/api/networking/NetworkedBlockEntity;)V", at = @At(value = "INVOKE",
            target = "Ljava/util/List;isEmpty()Z",
            remap = false), require = 1, allow = 1, remap = false)
    private boolean exile$noWorkingNode(boolean empty) {
        return empty || FrameTelemetry.nativeInhibited((BlockEntity) (Object) this);
    }
}
