package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.client.SpeciesBody;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An account cape hangs from its wearer's build (docs/characters.md, Species bodies): from the neck and back before the
 * swing, as wide and long as the build after it. The worn cloak does the same in its own layer (CloakLayer).
 */
@Mixin(CapeLayer.class)
public abstract class SpeciesBackMixin {
    private static final String RENDER =
            "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V";

    @Inject(method = RENDER, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V",
            ordinal = 0, shift = At.Shift.AFTER))
    private void exile$capeBack(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                                float a, float b, float c, float d, float e, float f, CallbackInfo ci) {
        SpeciesBody.back(pose, SpeciesBody.of(player));
    }

    @Inject(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/PlayerModel;renderCloak(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
    private void exile$capeHang(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                                float a, float b, float c, float d, float e, float f, CallbackInfo ci) {
        SpeciesBody.hang(pose, SpeciesBody.of(player));
    }
}
