package net.saksolm.monsterexpansion.entity.client;

import net.minecraft.util.FastColor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.custom.projectile.DistortionOrbProjectile;

public class DistortionOrbRenderer extends EntityRenderer<DistortionOrbProjectile> {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/distortion_orb.png");
   private final DistortionOrbModel<DistortionOrbProjectile> model;

   public DistortionOrbRenderer(Context pContext) {
      super(pContext);
      this.model = new DistortionOrbModel(pContext.bakeLayer(DistortionOrbModel.LAYER_LOCATION));
   }

   public void render(DistortionOrbProjectile pEntity, float pEntityYaw, float pPartialTick, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight) {
      pPoseStack.pushPose();
      pPoseStack.scale(3.0F, 3.0F, 3.0F);
      VertexConsumer vertexconsumer = pBuffer.getBuffer(RenderType.entityTranslucent(this.getTextureLocation(pEntity)));
      this.model.setupAnim(pEntity, 0.0F, 0.0F, (float)pEntity.tickCount + pPartialTick, 0.0F, 0.0F);
      this.model.renderToBuffer(pPoseStack, vertexconsumer, pPackedLight, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.colorFromFloat(0.75F, 1.0F, 1.0F, 1.0F));
      pPoseStack.popPose();
      super.render(pEntity, pEntityYaw, pPartialTick, pPoseStack, pBuffer, pPackedLight);
   }

   public ResourceLocation getTextureLocation(DistortionOrbProjectile pEntity) {
      return TEXTURE;
   }
}
