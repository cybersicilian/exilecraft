package net.saksolm.monsterexpansion.entity.animations;

import net.saksolm.monsterexpansion.entity.util.AnimationBlender;
import net.saksolm.monsterexpansion.entity.util.SmoothRotator;

public class RhyzaAnimationState {
   private final SmoothRotator[] yawRotators;
   private final AnimationBlender globalBlender = new AnimationBlender();

   public RhyzaAnimationState() {
      int SPINE_BONE_COUNT = 12;
      this.yawRotators = new SmoothRotator[12];

      for (int i = 0; i < 12; i++) {
         this.yawRotators[i] = new SmoothRotator(0.0F);
      }
   }

   public SmoothRotator[] getYawRotators() {
      return this.yawRotators;
   }

   public AnimationBlender getGlobalBlender() {
      return this.globalBlender;
   }
}
