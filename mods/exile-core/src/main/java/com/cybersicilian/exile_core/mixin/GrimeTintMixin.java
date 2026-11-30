package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.body.GrimeSync;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A grimy player's skin renders tinted brown (#908); the body model only, so armour and held items keep their colour. */
@Mixin(LivingEntityRenderer.class)
abstract class GrimeTintMixin {
    @ModifyArg(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"),
            index = 4)
    private int exile$grimeTint(int color, @Local(argsOnly = true) LivingEntity entity) {
        return GrimeSync.tint(entity, color);
    }
}
