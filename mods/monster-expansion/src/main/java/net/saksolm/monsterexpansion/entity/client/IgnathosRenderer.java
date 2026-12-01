package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.entity.layers.MonsterModelLayers;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

public class IgnathosRenderer extends MobRenderer<IgnathosEntity, IgnathosModel<IgnathosEntity>> {
   private static final ResourceLocation BASE_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/ignathos.png");

   public IgnathosRenderer(Context pContext) {
      super(pContext, new IgnathosModel(pContext.bakeLayer(MonsterModelLayers.IGNATHOS_LAYER)), 2.0F);
      this.addLayer(new IgnathosBlockLayer(this));
      this.addLayer(new IgnathosTailCutLayer(this));
      this.addLayer(
         new RenderLayer<IgnathosEntity, IgnathosModel<IgnathosEntity>>(this) {
            private final HashMap<Integer, Long> lastGameTimeByEntity = new HashMap<>();

            public void render(
               PoseStack poseStack,
               MultiBufferSource buffer,
               int packedLight,
               IgnathosEntity entity,
               float limbSwing,
               float limbSwingAmount,
               float partialTicks,
               float ageInTicks,
               float netHeadYaw,
               float headPitch
            ) {
               long currentGameTime = entity.level().getGameTime();
               if (!Minecraft.getInstance().isPaused() && currentGameTime != this.lastGameTimeByEntity.getOrDefault(entity.getId(), -1L)) {
                  this.lastGameTimeByEntity.put(entity.getId(), currentGameTime);
                  if (entity.hasFuel()) {
                     PoseStack cleanStack = new PoseStack();
                     float bodyYaw = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
                     cleanStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
                     cleanStack.scale(-1.0F, -1.0F, 1.0F);
                     cleanStack.scale(1.2F, 1.2F, 1.2F);
                     cleanStack.translate(0.25, -1.75, -0.4);
                     ((IgnathosModel)this.getParentModel()).translateToJaw(cleanStack);
                     double jawWidth = 0.625;
                     double jawLength = 0.625;
                     double randomX = (Math.random() - 0.5) * jawWidth;
                     double randomZ = (Math.random() - 0.5) * jawLength;
                     cleanStack.translate(randomX, 0.2, randomZ);
                     Vector3f offset = cleanStack.last().pose().getTranslation(new Vector3f());
                     double worldX = Mth.lerp((double)partialTicks, entity.xo, entity.getX()) + (double)offset.x();
                     double worldY = Mth.lerp((double)partialTicks, entity.yo, entity.getY()) + (double)offset.y();
                     double worldZ = Mth.lerp((double)partialTicks, entity.zo, entity.getZ()) + (double)offset.z();
                     if (Math.random() < 0.07F) {
                        entity.level().addParticle((ParticleOptions)ModParticles.FLAME_GLOB.get(), worldX, worldY, worldZ, 0.0, 0.0, 0.0);
                     }

                     if (Math.random() < 0.25) {
                        ColorParticleOptions smokeOptions = new ColorParticleOptions(
                           (ParticleType<ColorParticleOptions>)ModParticles.SMOKE.get(), 0.25F, 0.25F, 0.25F, 0.3F, entity.getId()
                        );
                        entity.level().addParticle(smokeOptions, worldX, worldY, worldZ, 0.0, 0.0, 0.0);
                     }
                  }
               }
            }
         }
      );
   }

   @Nullable
   protected RenderType getRenderType(IgnathosEntity pLivingEntity, boolean pBodyVisible, boolean pTranslucent, boolean pGlowing) {
      return super.getRenderType(pLivingEntity, pBodyVisible, pTranslucent, pGlowing);
   }

   public ResourceLocation getTextureLocation(IgnathosEntity rakothEntity) {
      return BASE_TEXTURE;
   }

   protected void setupRotations(IgnathosEntity pEntityLiving, PoseStack pPoseStack, float pAgeInTicks, float pRotationYaw, float pPartialTicks) {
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

   protected void scale(IgnathosEntity entity, PoseStack poseStack, float partialTickTime) {
      float s = 1.2F * entity.getEntityScale();
      poseStack.scale(s, s, s);
   }
}
