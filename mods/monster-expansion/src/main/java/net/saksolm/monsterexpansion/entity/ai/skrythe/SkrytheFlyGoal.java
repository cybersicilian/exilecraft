package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class SkrytheFlyGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private SkrytheFlyGoal.Phase currentPhase;

   public SkrytheFlyGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.FLY;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.FLY;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.getNavigation().stop();
      int chanceMul = 0;
      if (this.skrythe.rightWingBroken || this.skrythe.leftWingBroken) {
         chanceMul = 1;
         if (this.skrythe.rightWingBroken && this.skrythe.leftWingBroken) {
            chanceMul = 2;
         }
      }

      if (chanceMul > 0) {
         double baseChance = 0.25;
         double finalChance = baseChance * (double)chanceMul;
         if (this.skrythe.getRandom().nextDouble() < finalChance) {
            this.currentPhase = SkrytheFlyGoal.Phase.FAIL;
            this.skrythe.setFlyState(SkrytheEntity.FlyState.FAIL.ordinal());
         } else {
            this.currentPhase = SkrytheFlyGoal.Phase.SUCCESS;
            this.skrythe.setFlyState(SkrytheEntity.FlyState.SUCCESS.ordinal());
         }
      } else {
         this.currentPhase = SkrytheFlyGoal.Phase.SUCCESS;
         this.skrythe.setFlyState(SkrytheEntity.FlyState.SUCCESS.ordinal());
      }
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.FLY) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.currentPhase = null;
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case SUCCESS:
            if (this.tickCount == 5) {
               this.skrythe.setDeltaMovement(0.0, 0.25, 0.0);
               this.skrythe.enableFly();
            }

            if (this.tickCount > 15) {
               this.isExecuting = false;
            }
            break;
         case FAIL:
            if (this.tickCount == 7) {
               this.skrythe.setDeltaMovement(0.0, 0.5, 0.0);
            }

            if (this.tickCount == 13) {
               this.skrythe.setDeltaMovement(0.0, -1.0, 0.0);
            }

            if (this.tickCount > 35) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      SUCCESS,
      FAIL;
   }
}
