package com.cybersicilian.exile_core.mixin.compat.accessories.client;

import com.cybersicilian.exile_core.vanity.dye.CarriedDye;
import com.cybersicilian.exile_core.vanity.dye.client.DyedBuffers;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * A dyed Accessories piece whose renderer draws a model of its own (#3181, follow-up to #1538): Accessories' render
 * layer hands each piece's renderer a buffer, and this wraps it in the piece's carried dye ({@code CarriedDye}), as
 * {@code CompanionDyeMixin} does for creatures. The layer draws in the wearer's model space, so a blend runs feet to
 * head ({@link DyedBuffers#worn}). A piece drawn through the item renderer meets the same dye in {@code ItemDyeMixin}:
 * its dyed render type is not dyeable again, so it is not dyed twice. Names no Accessories class, so it builds without
 * the jar; applied only with Accessories ({@code CompatMixinPlugin}); {@code require = 0} so a change in Accessories
 * leaves the piece undyed rather than failing the load.
 */
@Mixin(targets = "io.wispforest.accessories.client.AccessoriesRenderLayer")
public abstract class AccessoryDyeMixin {
    private static final String RENDER = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V";
    private static final String PIECE = "Lio/wispforest/accessories/api/client/AccessoryRenderer;render(Lnet/minecraft/world/item/ItemStack;Lio/wispforest/accessories/api/slot/SlotReference;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/model/EntityModel;Lnet/minecraft/client/renderer/MultiBufferSource;IFFFFFF)V";

    @ModifyArgs(method = RENDER, at = @At(value = "INVOKE", target = PIECE), require = 0)
    private void exile$dyedPiece(Args args, @Local(argsOnly = true) LivingEntity wearer) {
        ItemStack piece = args.get(0);
        PoseStack pose = args.get(2);
        MultiBufferSource buffer = args.get(4);
        args.set(4, DyedBuffers.worn(buffer, pose, CarriedDye.of(piece), wearer));
    }
}
