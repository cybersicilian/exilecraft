package net.saksolm.monsterexpansion.entity.client;

import net.minecraft.util.FastColor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.custom.projectile.TarSlugMarkerEntity;

public class TarSlugMarkerRenderer extends EntityRenderer<TarSlugMarkerEntity> {
   private static final ResourceLocation BASE_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/tar_slug.png");
   private final TarSlugMarkerModel<TarSlugMarkerEntity> model;

   public TarSlugMarkerRenderer(Context pContext) {
      super(pContext);
      this.model = new TarSlugMarkerModel<>(pContext.bakeLayer(TarSlugMarkerModel.LAYER_LOCATION));
   }

   public void render(TarSlugMarkerEntity pEntity, float pEntityYaw, float pPartialTicks, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight) {
      int lifeTicks = pEntity.getLifeTicks();
      int lifeSpan = pEntity.getLifeSpan();
      int fadeDuration = 20;
      float darkProgress = Math.min(1.0F, (float)lifeTicks / (float)lifeSpan);
      float rgb = 1.0F - darkProgress;
      float alpha = 1.0F;
      if (lifeTicks > lifeSpan) {
         float fadeProgress = Math.min(1.0F, (float)(lifeTicks - lifeSpan) / (float)fadeDuration);
         alpha = 1.0F - fadeProgress;
      }

      pPoseStack.pushPose();
      pPoseStack.scale(-1.0F, -1.0F, 1.0F);
      pPoseStack.translate(0.0F, -1.5F, 0.0F);
      pPoseStack.mulPose(Axis.YP.rotationDegrees(180.0F - pEntity.getYRot()));
      this.model.setupAnim(pEntity, 0.0F, 0.0F, (float)pEntity.tickCount + pPartialTicks, 0.0F, 0.0F);
      this.model
         .renderToBuffer(pPoseStack, pBuffer.getBuffer(RenderType.entityTranslucentEmissive(this.getTextureLocation(pEntity))), 15728880, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.colorFromFloat(alpha, rgb, rgb, rgb));
      pPoseStack.popPose();
      super.render(pEntity, pEntityYaw, pPartialTicks, pPoseStack, pBuffer, pPackedLight);
   }

   public ResourceLocation getTextureLocation(TarSlugMarkerEntity pEntity) {
      return BASE_TEXTURE;
   }
}
