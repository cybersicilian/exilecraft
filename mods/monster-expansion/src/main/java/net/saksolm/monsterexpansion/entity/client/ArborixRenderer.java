package net.saksolm.monsterexpansion.entity.client;

import com.google.common.collect.Maps;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Pose;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import net.saksolm.monsterexpansion.entity.variant.ArborixVariant;
import org.jetbrains.annotations.Nullable;

public class ArborixRenderer extends MobRenderer<ArborixEntity, ArborixModel<ArborixEntity>> {
   private static final Map<ArborixVariant, ResourceLocation> LOCATION_BY_VARIANT = (Map<ArborixVariant, ResourceLocation>)Util.make(
      Maps.newEnumMap(ArborixVariant.class), map -> {
         map.put(ArborixVariant.ORANGE, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_orange.png"));
         map.put(ArborixVariant.OCEAN, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_ocean.png"));
         map.put(ArborixVariant.RED, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_red.png"));
         map.put(ArborixVariant.TIGER, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_tiger.png"));
         map.put(ArborixVariant.CANDY, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_candy.png"));
         map.put(ArborixVariant.PALE, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_pale.png"));
         map.put(ArborixVariant.GRIM, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_grim.png"));
         map.put(ArborixVariant.BERRY, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_berry.png"));
         map.put(ArborixVariant.ACID, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_acid.png"));
         map.put(ArborixVariant.LAVENDER, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_lavender.png"));
      }
   );

   public ArborixRenderer(Context pContext) {
      super(pContext, new ArborixModel(pContext.bakeLayer(ArborixModel.LAYER_LOCATION)), 2.0F);
      this.addLayer(new ArborixSaddleLayer(this, pContext));
      this.addLayer(new ArborixRoyalCosmeticLayer(this, pContext));
   }

   @Nullable
   protected RenderType getRenderType(ArborixEntity pLivingEntity, boolean pBodyVisible, boolean pTranslucent, boolean pGlowing) {
      return super.getRenderType(pLivingEntity, pBodyVisible, pTranslucent, pGlowing);
   }

   public ResourceLocation getTextureLocation(ArborixEntity arborixEntity) {
      return LOCATION_BY_VARIANT.get(arborixEntity.getVariant());
   }

   public void render(ArborixEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
      super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
   }

   protected void setupRotations(ArborixEntity pEntityLiving, PoseStack pPoseStack, float pAgeInTicks, float pRotationYaw, float pPartialTicks) {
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

   protected void scale(ArborixEntity entity, PoseStack poseStack, float partialTickTime) {
      poseStack.scale(0.9F, 0.9F, 0.9F);
   }

   public ArborixModel<ArborixEntity> getModel() {
      return (ArborixModel<ArborixEntity>)this.model;
   }
}
