package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.Vanity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A worn cloak hides the account cape under it (the cloak layer draws the cloak). */
@Mixin(CapeLayer.class)
public abstract class CapeLayerCloakMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void exile$cloakHidesCape(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                                      float a, float b, float c, float d, float e, float f, CallbackInfo ci) {
        if (!Vanity.cape(player).isEmpty()) ci.cancel();
    }
}
