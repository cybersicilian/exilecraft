package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.dye.CarriedDye;
import com.cybersicilian.exile_core.vanity.dye.client.DyedBuffers;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A piece carrying a dye ({@code vanity/dye/CarriedDye}, #1538: the paraglider, Accessories pieces) draws in it
 * wherever the item renderer draws it: held, open overhead while gliding, worn by an accessory renderer that draws the
 * item, dropped, and in slots. A blend runs up the item's unit cube.
 */
@Mixin(ItemRenderer.class)
public abstract class ItemDyeMixin {
    @ModifyVariable(method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V",
            at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource exile$dyedPiece(MultiBufferSource buffer, @Local(argsOnly = true) ItemStack stack,
                                              @Local(argsOnly = true) PoseStack pose) {
        return DyedBuffers.whole(buffer, pose, CarriedDye.of(stack), null, -0.5f, 0.5f);
    }
}
