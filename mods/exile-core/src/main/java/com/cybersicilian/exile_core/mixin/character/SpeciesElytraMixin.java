package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile.rules.look.Build;
import com.cybersicilian.exile_core.character.client.SpeciesBody;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Elytra sit on their wearer's build (docs/characters.md, Species bodies): at its neck and back, as wide and long. */
@Mixin(ElytraLayer.class)
public abstract class SpeciesElytraMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0,
                    shift = At.Shift.AFTER))
    private void exile$elytraBack(PoseStack pose, MultiBufferSource buffer, int light, LivingEntity entity,
                                  float a, float b, float c, float d, float e, float f, CallbackInfo ci) {
        Build build = SpeciesBody.of(entity);
        SpeciesBody.back(pose, build);
        SpeciesBody.hang(pose, build);
    }
}
