package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.effect.SmashedGroundEffectEntity;

public class SmashedGroundRenderer extends EntityRenderer<SmashedGroundEffectEntity> {
   public SmashedGroundRenderer(Context pContext) {
      super(pContext);
   }

   public void render(
      SmashedGroundEffectEntity pEntity, float pEntityYaw, float pPartialTick, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight
   ) {
      BlockRenderDispatcher blockRenderer = Minecraft.getInstance().getBlockRenderer();
      float ageInTicks = (float)pEntity.tickCount + pPartialTick;
      float lifetime = (float)pEntity.getAnimationDuration();
      float maxRadius = pEntity.getMaxRadius();
      Vec3 centerPos = pEntity.position();
      float MAX_TILT_DEGREES = 30.0F;
      float transitionTime = 0.01F;

      for (int i = 0; i < pEntity.blocksToAnimate.size(); i++) {
         BlockPos pos = pEntity.blocksToAnimate.get(i);
         BlockState state = pEntity.blockStates.get(i);
         if (!state.isAir()) {
            float progress = ageInTicks / lifetime;
            if (!(progress > 1.0F)) {
               float animationIntensity;
               if (progress < 0.01F) {
                  animationIntensity = progress / 0.01F;
               } else if (progress > 0.99F) {
                  float outProgress = (progress - 0.99F) / 0.01F;
                  animationIntensity = 1.0F - outProgress;
               } else {
                  animationIntensity = 1.0F;
               }

               animationIntensity = Mth.clamp(animationIntensity, 0.0F, 1.0F);
               pPoseStack.pushPose();
               pPoseStack.translate(
                  (double)pos.getX() - centerPos.x,
                  (double)pos.getY() - centerPos.y + 0.01F,
                  (double)pos.getZ() - centerPos.z
               );
               RandomSource seededRandom = RandomSource.create(pos.asLong());
               float maxRandomXRot = (seededRandom.nextFloat() - 0.5F) * 30.0F;
               float maxRandomZRot = (seededRandom.nextFloat() - 0.5F) * 30.0F;
               pPoseStack.mulPose(Axis.XP.rotationDegrees(maxRandomXRot * animationIntensity));
               pPoseStack.mulPose(Axis.ZP.rotationDegrees(maxRandomZRot * animationIntensity));
               RenderType renderType = ItemBlockRenderTypes.getRenderType(state, false);
               VertexConsumer vertexConsumer = pBuffer.getBuffer(renderType);
               blockRenderer.renderBatched(state, pos.above(), pEntity.level(), pPoseStack, vertexConsumer, false, pEntity.level().getRandom());
               pPoseStack.popPose();
            }
         }
      }
   }

   public ResourceLocation getTextureLocation(SmashedGroundEffectEntity smashedGroundEffectEntity) {
      return null;
   }
}
