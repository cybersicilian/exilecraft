package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.custom.projectile.SupercooledOrbEntity;

public class SupercooledOrbRenderer extends EntityRenderer<SupercooledOrbEntity> {
   private static final ResourceLocation BASE_TEXTURE = new ResourceLocation("monsterexpansion", "textures/entity/supercooled_orb.png");
   private final SupercooledOrbModel model;

   public SupercooledOrbRenderer(Context pContext) {
      super(pContext);
      this.model = new SupercooledOrbModel(pContext.bakeLayer(SupercooledOrbModel.LAYER_LOCATION));
   }

   public void render(SupercooledOrbEntity pEntity, float pEntityYaw, float pPartialTicks, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight) {
      pPoseStack.pushPose();
      pPoseStack.scale(-1.0F, -1.0F, 1.0F);
      pPoseStack.translate(0.0F, -1.5F, 0.0F);
      pPoseStack.mulPose(Axis.YP.rotationDegrees(180.0F - pEntity.getYRot()));
      this.model.setupAnim(pEntity, 0.0F, 0.0F, (float)pEntity.tickCount + pPartialTicks, 0.0F, 0.0F);
      this.model
         .renderToBuffer(
            pPoseStack, pBuffer.getBuffer(this.model.renderType(this.getTextureLocation(pEntity))), pPackedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F
         );
      pPoseStack.popPose();
      super.render(pEntity, pEntityYaw, pPartialTicks, pPoseStack, pBuffer, pPackedLight);
   }

   public ResourceLocation getTextureLocation(SupercooledOrbEntity pEntity) {
      return BASE_TEXTURE;
   }
}
