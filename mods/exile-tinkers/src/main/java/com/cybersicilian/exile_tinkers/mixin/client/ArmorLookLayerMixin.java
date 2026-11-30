package com.cybersicilian.exile_tinkers.mixin.client;

import com.cybersicilian.exile_tinkers.look.client.LookRenderers;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A worn piece with a look ({@code look/Looks}) is drawn by its look's renderer instead of its own model. NeoForge's
 * armor layer draws every piece through this overload of {@code renderArmorPiece}.
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class ArmorLookLayerMixin<T extends LivingEntity, M extends HumanoidModel<T>, A extends HumanoidModel<T>>
        extends RenderLayer<T, M> {
    private ArmorLookLayerMixin(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @SuppressWarnings("unchecked")
    @Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;"
            + "ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V", at = @At("HEAD"), cancellable = true)
    private void exile$drawLook(PoseStack pose, MultiBufferSource buffers, T entity, EquipmentSlot slot, int light,
                                A model, float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                                float netHeadYaw, float headPitch, CallbackInfo ci) {
        HumanoidModel<LivingEntity> body = (HumanoidModel<LivingEntity>) (HumanoidModel<?>) getParentModel();
        if (LookRenderers.draw(entity, slot, pose, buffers, light, body, partialTick)) {
            ci.cancel();
        }
    }
}
