package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.client.DyedBuffers;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A player's head row dye colours what the head layer draws (#1567): a mob head, a carved pumpkin or a block worn as
 * a hat, shown from the vanity head place or the helmet slot ({@link HeadLayerVanityMixin}). Same buffer swap as the
 * armour layer ({@link ArmorLayerDyeMixin}); the target names the typed {@code render}, not its bridge.
 */
@Mixin(CustomHeadLayer.class)
public abstract class HeadLayerDyeMixin {
    private static final String RENDER = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V";

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource exile$dyedHead(MultiBufferSource buffer, @Local(argsOnly = true) PoseStack pose,
                                             @Local(argsOnly = true) LivingEntity entity) {
        return DyedBuffers.begin(buffer, pose, entity, Place.HEAD);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void exile$dyedHeadDone(CallbackInfo ci) { DyedBuffers.end(); }
}
