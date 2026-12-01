package net.saksolm.monsterexpansion.entity.util;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;

public class AnimationBlender {
   private final Map<ModelPart, BoneTransform> offsets = new HashMap<>();
   private final Map<ModelPart, BoneTransform> lastDisplayedSnapshot = new HashMap<>();
   private float blendDuration = 0.0F;
   private float blendStartAge = 0.0F;
   private boolean isBlending = false;
   private long lastAnimHash = 0L;
   private long lastAnimHashHi = 0L;

   public boolean detectTransition(Map<ModelPart, BoneTransform> currentState, float blendDuration, float ageInTicks, long currentAnimHash) {
      return this.detectTransition(currentState, blendDuration, ageInTicks, currentAnimHash, 0L);
   }

   public boolean detectTransition(
      Map<ModelPart, BoneTransform> currentState, float blendDuration, float ageInTicks, long currentAnimHash, long currentAnimHashHi
   ) {
      boolean hadPrevious = this.lastAnimHash != 0L || this.lastAnimHashHi != 0L;
      boolean transitionDetected = hadPrevious && (currentAnimHash != this.lastAnimHash || currentAnimHashHi != this.lastAnimHashHi);
      this.lastAnimHash = currentAnimHash;
      this.lastAnimHashHi = currentAnimHashHi;
      if (transitionDetected && !this.lastDisplayedSnapshot.isEmpty()) {
         this.offsets.clear();
         currentState.forEach((part, newTarget) -> {
            BoneTransform displayed = this.lastDisplayedSnapshot.get(part);
            if (displayed != null) {
               this.offsets.put(part, BoneTransform.offset(displayed, newTarget));
            }
         });
         this.startBlend(blendDuration, ageInTicks);
      }

      return transitionDetected;
   }

   public void applyBlending(Map<ModelPart, BoneTransform> currentState, float ageInTicks) {
      if (!this.isBlending) {
         this.lastDisplayedSnapshot.clear();
         this.lastDisplayedSnapshot.putAll(currentState);
      } else {
         float elapsed = ageInTicks - this.blendStartAge;
         if (elapsed >= this.blendDuration) {
            this.isBlending = false;
            this.lastDisplayedSnapshot.clear();
            this.lastDisplayedSnapshot.putAll(currentState);
         } else {
            float progress = elapsed / this.blendDuration;
            float decayFactor = 1.0F - this.easeInOutCubic(progress);
            this.lastDisplayedSnapshot.clear();
            currentState.forEach((part, currentTransform) -> {
               BoneTransform offset = this.offsets.get(part);
               if (offset != null) {
                  BoneTransform result = BoneTransform.addScaled(currentTransform, offset, decayFactor);
                  result.applyTo(part);
                  this.lastDisplayedSnapshot.put(part, result);
               } else {
                  this.lastDisplayedSnapshot.put(part, currentTransform);
               }
            });
         }
      }
   }

   private float easeInOutCubic(float t) {
      return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow((double)(-2.0F * t + 2.0F), 3.0) / 2.0F;
   }

   private void startBlend(float durationTicks, float ageInTicks) {
      if (durationTicks <= 0.0F) {
         this.isBlending = false;
      } else {
         this.blendDuration = durationTicks;
         this.blendStartAge = ageInTicks;
         this.isBlending = true;
      }
   }

   public boolean isBlending() {
      return this.isBlending;
   }
}
