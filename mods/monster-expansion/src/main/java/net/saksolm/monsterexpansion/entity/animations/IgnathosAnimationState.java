package net.saksolm.monsterexpansion.entity.animations;

import net.saksolm.monsterexpansion.entity.util.AnimationBlender;

public class IgnathosAnimationState {
   private final AnimationBlender globalBlender = new AnimationBlender();

   public AnimationBlender getGlobalBlender() {
      return this.globalBlender;
   }
}
