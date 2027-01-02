package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.OritechPanelVeto;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "rearth.oritech.block.base.entity.ItemEnergyFrameInteractionBlockEntity", remap = false)
abstract class OritechDestroyerPanelMixin implements com.cybersicilian.exile_core.multiblock.form.FrameTelemetry.SignalConsumer {
    @ModifyExpressionValue(method = "canProgress", at = @At(value = "FIELD",
            target = "Lrearth/oritech/block/base/entity/ItemEnergyFrameInteractionBlockEntity;disabledViaRedstone:Z", opcode = Opcodes.GETFIELD), require = 1, allow = 1)
    private boolean exile$panelVeto(boolean disabled) {
        return OritechPanelVeto.disabled(disabled, (BlockEntity) (Object) this);
    }
}
