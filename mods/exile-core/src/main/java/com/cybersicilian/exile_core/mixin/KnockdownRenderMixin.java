package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.Knockdown;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class KnockdownRenderMixin {
    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void exile$prone(LivingEntity entity, PoseStack pose, float bob, float yaw, float partial,
                             float scale, CallbackInfo ci) {
        if (!entity.isAlive() || entity.isSleeping() || !Knockdown.down(entity)) return;
        pose.translate(0, entity.getBbWidth() * .5, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(90));
    }
}
