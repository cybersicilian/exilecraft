package net.saksolm.monsterexpansion.mixin;

import java.util.Optional;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.client.AnimationSystem;
import net.saksolm.monsterexpansion.client.TransformData;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ItemInHandLayer.class})
public abstract class ItemInHandLayerMixin {
   @Unique
   private static final float monsterexpansion$PIVOT_X = 0.0F;
   @Unique
   private static final float monsterexpansion$PIVOT_Y = 11.0F;
   @Unique
   private static final float monsterexpansion$PIVOT_Z = 0.0F;

   @Inject(
      method = {"renderArmWithItem"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
         shift = Shift.AFTER
      )}
   )
   private void monsterexpansion$modifyItemRender(
      LivingEntity entity,
      ItemStack stack,
      ItemDisplayContext displayContext,
      HumanoidArm arm,
      PoseStack poseStack,
      MultiBufferSource buffer,
      int light,
      CallbackInfo ci
   ) {
      Optional.ofNullable(entity.getCapability(ModCapabilities.ACTION_ANIMATOR)).ifPresent(cap -> {
         if (cap.isPlaying()) {
            ResourceLocation animId = cap.getAnimationID();
            AnimationSystem.AnimationClip clip = AnimationSystem.getAnimation(animId);
            if (clip != null) {
               float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
               float maxTicks = (float)cap.getLength();
               float currentTick = Math.max(0.0F, maxTicks - (float)cap.getTimer() + partialTicks);
               float timeInSeconds = currentTick / 20.0F;
               String boneName = arm == HumanoidArm.RIGHT ? "right_item" : "left_item";
               Vector3f targetRot = new Vector3f(0.0F, 0.0F, 0.0F);
               Vector3f targetPos = new Vector3f(0.0F, 0.0F, 0.0F);
               if (clip.bones.containsKey(boneName)) {
                  AnimationSystem.BoneAnimation bone = clip.bones.get(boneName);
                  targetRot = bone.getRotationAt(timeInSeconds);
                  targetPos = bone.getPositionAt(timeInSeconds);
               }

               float blendAlpha = 1.0F;
               int transitionTimer = cap.getTransitionTimer();
               int transitionDuration = cap.getTransitionDuration();
               if (transitionDuration > 0 && transitionTimer < transitionDuration) {
                  blendAlpha = (float)transitionTimer / (float)transitionDuration;
               }

               Vector3f finalRot = targetRot;
               Vector3f finalPos = targetPos;
               if (blendAlpha < 1.0F) {
                  Map<String, TransformData> snapshot = cap.getSnapshot();
                  TransformData startData = null;
                  if (snapshot != null) {
                     startData = snapshot.get(boneName);
                  }

                  if (startData != null) {
                     float easedAlpha = blendAlpha;
                     float diffX = Math.abs(monsterexpansion$angleDiff(startData.rotation.x(), targetRot.x()));
                     float diffY = Math.abs(monsterexpansion$angleDiff(startData.rotation.y(), targetRot.y()));
                     float diffZ = Math.abs(monsterexpansion$angleDiff(startData.rotation.z(), targetRot.z()));
                     float maxDiff = Math.max(Math.max(diffX, diffY), diffZ);
                     if (maxDiff > 45.0F) {
                        easedAlpha = monsterexpansion$easeInOutCubic(blendAlpha);
                     }

                     finalRot = monsterexpansion$lerpRotation(startData.rotation, targetRot, easedAlpha);
                     finalPos = new Vector3f(startData.position).lerp(targetPos, easedAlpha);
                  }
               }

               poseStack.translate(0.0F, 0.6875F, 0.0F);
               poseStack.translate(finalPos.x() / 16.0F, -finalPos.y() / 16.0F, finalPos.z() / 16.0F);
               poseStack.mulPose(Axis.ZP.rotationDegrees(finalRot.z()));
               poseStack.mulPose(Axis.YP.rotationDegrees(finalRot.y()));
               poseStack.mulPose(Axis.XP.rotationDegrees(finalRot.x()));
               poseStack.translate(-0.0F, -0.6875F, -0.0F);
            }
         }
      });
   }

   @Unique
   private static float monsterexpansion$easeInOutCubic(float t) {
      return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow((double)(-2.0F * t + 2.0F), 3.0) / 2.0F;
   }

   @Unique
   private static Vector3f monsterexpansion$lerpRotation(Vector3f start, Vector3f end, float alpha) {
      return new Vector3f(
         monsterexpansion$rotLerp(start.x(), end.x(), alpha),
         monsterexpansion$rotLerp(start.y(), end.y(), alpha),
         monsterexpansion$rotLerp(start.z(), end.z(), alpha)
      );
   }

   @Unique
   private static float monsterexpansion$rotLerp(float start, float end, float alpha) {
      float diff = monsterexpansion$angleDiff(start, end);
      return start + alpha * diff;
   }

   @Unique
   private static float monsterexpansion$angleDiff(float start, float end) {
      float diff = end - start;

      while (diff < -180.0F) {
         diff += 360.0F;
      }

      while (diff >= 180.0F) {
         diff -= 360.0F;
      }

      return diff;
   }
}
