package net.saksolm.monsterexpansion.entity.animations;

import net.saksolm.monsterexpansion.entity.util.AnimationBlender;
import net.saksolm.monsterexpansion.entity.util.SmoothRotator;

public class ArborixAnimationState {
   private final SmoothRotator[] upperBodyRotators;
   private final SmoothRotator[] tailRotators;
   private final SmoothRotator[] swimPitchRotators;
   private final AnimationBlender globalBlender = new AnimationBlender();

   public ArborixAnimationState() {
      this.upperBodyRotators = new SmoothRotator[4];

      for (int i = 0; i < 4; i++) {
         this.upperBodyRotators[i] = new SmoothRotator(0.0F);
      }

      this.tailRotators = new SmoothRotator[7];

      for (int i = 0; i < 7; i++) {
         this.tailRotators[i] = new SmoothRotator(0.0F);
      }

      this.swimPitchRotators = new SmoothRotator[11];

      for (int i = 0; i < 11; i++) {
         this.swimPitchRotators[i] = new SmoothRotator(0.0F);
      }
   }

   public SmoothRotator[] getUpperBodyRotators() {
      return this.upperBodyRotators;
   }

   public SmoothRotator[] getTailRotators() {
      return this.tailRotators;
   }

   public SmoothRotator[] getSwimPitchRotators() {
      return this.swimPitchRotators;
   }

   public AnimationBlender getGlobalBlender() {
      return this.globalBlender;
   }
}
