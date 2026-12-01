package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.saksolm.monsterexpansion.entity.custom.effect.ShockwaveEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public class ShockwaveRenderer extends EntityRenderer<ShockwaveEntity> {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/effect/shockwave.png");

   public ShockwaveRenderer(Context pContext) {
      super(pContext);
   }

   public void render(ShockwaveEntity pEntity, float pEntityYaw, float pPartialTick, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight) {
      float radius = pEntity.getRadius();
      float maxRadius = pEntity.getMaxRadius();
      float lifetime = (float)pEntity.getLifetime();
      if (lifetime != 0.0F) {
         float alpha = 1.0F - ((float)pEntity.tickCount + pPartialTick) / lifetime;
         if (!(alpha <= 0.0F)) {
            pPoseStack.pushPose();
            pPoseStack.translate(0.0, 0.05, 0.0);
            float yaw = Mth.lerp(pPartialTick, pEntity.yRotO, pEntity.getYRot());
            float pitch = Mth.lerp(pPartialTick, pEntity.xRotO, pEntity.getXRot());
            pPoseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            pPoseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            VertexConsumer vertexConsumer = pBuffer.getBuffer(RenderType.entityTranslucent(TEXTURE));
            Matrix4f matrix = pPoseStack.last().pose();
            Matrix3f normalMatrix = pPoseStack.last().normal();
            vertexConsumer.vertex(matrix, -radius, -radius, 0.0F)
               .color(1.0F, 1.0F, 1.0F, alpha)
               .uv(0.0F, 0.0F)
               .overlayCoords(OverlayTexture.NO_OVERLAY)
               .uv2(pPackedLight)
               .normal(normalMatrix, 0.0F, 0.0F, 1.0F)
               .endVertex();
            vertexConsumer.vertex(matrix, -radius, radius, 0.0F)
               .color(1.0F, 1.0F, 1.0F, alpha)
               .uv(0.0F, 1.0F)
               .overlayCoords(OverlayTexture.NO_OVERLAY)
               .uv2(pPackedLight)
               .normal(normalMatrix, 0.0F, 0.0F, 1.0F)
               .endVertex();
            vertexConsumer.vertex(matrix, radius, radius, 0.0F)
               .color(1.0F, 1.0F, 1.0F, alpha)
               .uv(1.0F, 1.0F)
               .overlayCoords(OverlayTexture.NO_OVERLAY)
               .uv2(pPackedLight)
               .normal(normalMatrix, 0.0F, 0.0F, 1.0F)
               .endVertex();
            vertexConsumer.vertex(matrix, radius, -radius, 0.0F)
               .color(1.0F, 1.0F, 1.0F, alpha)
               .uv(1.0F, 0.0F)
               .overlayCoords(OverlayTexture.NO_OVERLAY)
               .uv2(pPackedLight)
               .normal(normalMatrix, 0.0F, 0.0F, 1.0F)
               .endVertex();
            pPoseStack.popPose();
            super.render(pEntity, pEntityYaw, pPartialTick, pPoseStack, pBuffer, pPackedLight);
         }
      }
   }

   public ResourceLocation getTextureLocation(ShockwaveEntity pEntity) {
      return TEXTURE;
   }
}
