package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.dye.client.DyedBuffers;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A player's row dye colours that armour piece: the piece is drawn through a buffer source that swaps textured entity
 * render types for dyed ones ({@link DyedBuffers}), so the armour, its trim and any modded armour model drawn through
 * the buffer are dyed, and the glint is not. Same NeoForge overload as {@link ArmorLayerVanityMixin} (#519).
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class ArmorLayerDyeMixin {
    private static final String PIECE = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V";

    @ModifyVariable(method = PIECE, at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource exile$dyedBuffer(MultiBufferSource buffer, @Local(argsOnly = true) PoseStack pose,
                                               @Local(argsOnly = true) LivingEntity entity, @Local(argsOnly = true) EquipmentSlot slot) {
        return DyedBuffers.begin(buffer, pose, entity, slot);
    }

    @Inject(method = PIECE, at = @At("RETURN"))
    private void exile$dyedBufferDone(CallbackInfo ci) { DyedBuffers.end(); }
}
