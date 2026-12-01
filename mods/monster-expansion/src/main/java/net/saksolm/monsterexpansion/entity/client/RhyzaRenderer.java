package net.saksolm.monsterexpansion.entity.client;

import net.minecraft.util.FastColor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.entity.layers.MonsterModelLayers;
import org.jetbrains.annotations.Nullable;

public class RhyzaRenderer extends MobRenderer<RhyzaEntity, RhyzaModel<RhyzaEntity>> {
   private static final ResourceLocation BASE_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/rhyza.png");
   private static final ResourceLocation ENRAGED_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/rhyza_enraged.png");

   public RhyzaRenderer(Context pContext) {
      super(pContext, new RhyzaModel(pContext.bakeLayer(MonsterModelLayers.RHYZA_LAYER)), 2.0F);
      this.addLayer(new RhyzaEnrageLayer(this));
   }

   @Nullable
   protected RenderType getRenderType(RhyzaEntity pLivingEntity, boolean pBodyVisible, boolean pTranslucent, boolean pGlowing) {
      return pLivingEntity.isEnraged()
         ? RenderType.entityTranslucent(this.getTextureLocation(pLivingEntity))
         : super.getRenderType(pLivingEntity, pBodyVisible, pTranslucent, pGlowing);
   }

   public ResourceLocation getTextureLocation(RhyzaEntity rhyzaEntity) {
      return rhyzaEntity.isEnraged() ? ENRAGED_TEXTURE : BASE_TEXTURE;
   }

   public void render(RhyzaEntity pEntity, float pEntityYaw, float pPartialTick, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight) {
      int fadeTicks = pEntity.getFadeTicks();
      int fadeDuration = 30;
      float alpha = 1.0F - Mth.clamp((float)fadeTicks / (float)fadeDuration, 0.0F, 1.0F);
      if (!(alpha <= 0.01F)) {
         pPoseStack.pushPose();
         float bodyYaw = Mth.rotLerp(pPartialTick, pEntity.yBodyRotO, pEntity.yBodyRot);
         float headYaw = Mth.rotLerp(pPartialTick, pEntity.yHeadRotO, pEntity.yHeadRot);
         float headPitch = Mth.lerp(pPartialTick, pEntity.xRotO, pEntity.getXRot());
         float netHeadYaw = headYaw - bodyYaw;
         float ageInTicks = this.getBob(pEntity, pPartialTick);
         this.setupRotations(pEntity, pPoseStack, ageInTicks, bodyYaw, pPartialTick);
         pPoseStack.scale(-1.0F, -1.0F, 1.0F);
         this.scale(pEntity, pPoseStack, pPartialTick);
         pPoseStack.translate(0.0F, -1.501F, 0.0F);
         float limbSwingAmount = pEntity.walkAnimation.speed(pPartialTick);
         float limbSwing = pEntity.walkAnimation.position(pPartialTick);
         if (pEntity.isBaby()) {
            limbSwing *= 3.0F;
         }

         ((RhyzaModel)this.model).prepareMobModel(pEntity, limbSwing, limbSwingAmount, pPartialTick);
         ((RhyzaModel)this.model).setupAnim(pEntity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
         RenderType renderType = RenderType.entityTranslucent(this.getTextureLocation(pEntity));
         VertexConsumer vertexConsumer = pBuffer.getBuffer(renderType);
         int packedOverlay = LivingEntityRenderer.getOverlayCoords(pEntity, 0.0F);
         ((RhyzaModel)this.model).renderToBuffer(pPoseStack, vertexConsumer, pPackedLight, packedOverlay, FastColor.ARGB32.colorFromFloat(alpha, 1.0F, 1.0F, 1.0F));
         pPoseStack.popPose();
      }
   }

   protected void setupRotations(RhyzaEntity pEntityLiving, PoseStack pPoseStack, float pAgeInTicks, float pRotationYaw, float pPartialTicks) {
      if (this.isShaking(pEntityLiving)) {
         pRotationYaw += (float)(Math.cos((double)pEntityLiving.tickCount * 3.25) * Math.PI * 0.4F);
      }

      if (!pEntityLiving.hasPose(Pose.SLEEPING)) {
         pPoseStack.mulPose(Axis.YP.rotationDegrees(180.0F - pRotationYaw));
      }

      if (pEntityLiving.isAutoSpinAttack()) {
         pPoseStack.mulPose(Axis.XP.rotationDegrees(-90.0F - pEntityLiving.getXRot()));
         pPoseStack.mulPose(Axis.YP.rotationDegrees(((float)pEntityLiving.tickCount + pPartialTicks) * -75.0F));
      } else if (pEntityLiving.hasPose(Pose.SLEEPING)) {
         Direction direction = pEntityLiving.getBedOrientation();
         float f1 = direction != null ? sleepDirectionToRotation(direction) : pRotationYaw;
         pPoseStack.mulPose(Axis.YP.rotationDegrees(f1));
         pPoseStack.mulPose(Axis.ZP.rotationDegrees(this.getFlipDegrees(pEntityLiving)));
         pPoseStack.mulPose(Axis.YP.rotationDegrees(270.0F));
      } else if (isEntityUpsideDown(pEntityLiving)) {
         pPoseStack.translate(0.0F, pEntityLiving.getBbHeight() + 0.1F, 0.0F);
         pPoseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
      }
   }

   private static float sleepDirectionToRotation(Direction pDirection) {
      return switch (pDirection) {
         case SOUTH -> 90.0F;
         case WEST -> 0.0F;
         case NORTH -> 270.0F;
         case EAST -> 180.0F;
         default -> 0.0F;
      };
   }

   protected void scale(RhyzaEntity entity, PoseStack pPoseStack, float partialTickTime) {
      float s = entity.getEntityScale();
      pPoseStack.scale(s, s, s);
   }
}
