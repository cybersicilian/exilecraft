package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.dye.CompanionDye;
import com.cybersicilian.exile_core.vanity.dye.client.DyedBuffers;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A dyed companion or mount ({@code vanity/dye/CompanionDye}, #1538) draws whole in its dye: the body and every layer
 * (collar, saddle, horse armour) go through the dyed buffer; text and leashes pass through undyed. The pose at the
 * head of {@code render} stands at the creature's feet, y up, so a blend runs feet to the top of its box.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class CompanionDyeMixin {
    @ModifyVariable(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource exile$dyedCompanion(MultiBufferSource buffer, @Local(argsOnly = true) PoseStack pose,
                                                  @Local(argsOnly = true) LivingEntity entity) {
        if (entity instanceof Player) return buffer;
        return DyedBuffers.whole(buffer, pose, CompanionDye.shown(entity), entity, 0f, entity.getBbHeight());
    }
}
