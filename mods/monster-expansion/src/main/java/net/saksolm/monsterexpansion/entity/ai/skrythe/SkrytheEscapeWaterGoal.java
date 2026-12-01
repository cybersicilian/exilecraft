package net.saksolm.monsterexpansion.entity.ai.skrythe;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class SkrytheEscapeWaterGoal extends Goal {
   private final SkrytheEntity skrythe;

   public SkrytheEscapeWaterGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
   }

   public boolean canUse() {
      return !this.skrythe.isAttacking() && this.skrythe.getFluidHeight(FluidTags.WATER) > this.skrythe.getFluidJumpThreshold();
   }

   public void start() {
      this.skrythe.enableFly();
      this.skrythe.setDeltaMovement(this.skrythe.getDeltaMovement().add(0.0, 0.6, 0.0));
   }
}
