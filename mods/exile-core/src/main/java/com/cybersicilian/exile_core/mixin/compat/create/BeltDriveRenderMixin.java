package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.belt.client.DrivePulleyRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The drive pulley's drums and fan (#2680, {@link DrivePulleyRenderer}) are drawn after Create's belt renderer, which
 * runs for every belt segment with or without Flywheel (it draws the items either way). Client only; applied only with
 * Create loaded.
 */
@Mixin(value = BeltRenderer.class, remap = false)
abstract class BeltDriveRenderMixin {
    @Inject(method = "renderSafe", at = @At("RETURN"))
    private void exile$drawPulley(BeltBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay,
                                  CallbackInfo ci) {
        DrivePulleyRenderer.draw(be, partialTicks, ms, buffer, light);
    }
}
