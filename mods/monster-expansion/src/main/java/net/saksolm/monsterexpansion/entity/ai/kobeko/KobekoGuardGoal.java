package net.saksolm.monsterexpansion.entity.ai.kobeko;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class KobekoGuardGoal extends Goal {
   private KobekoEntity kobeko;
   private int tickCount = 0;
   private KobekoGuardGoal.Phase currentPhase;
   private Vec3 retreatVector = Vec3.ZERO;
   private Vec3 pos;
   private boolean isExecuting = false;

   public KobekoGuardGoal(KobekoEntity kobeko) {
      this.kobeko = kobeko;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.kobeko.getTarget() != null && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.GUARD;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.GUARD;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.kobeko.getNavigation().stop();
      this.currentPhase = KobekoGuardGoal.Phase.HOLD;
      this.kobeko.setGuardState(KobekoEntity.GuardState.HOLD.ordinal());
      if (this.kobeko.getTarget() != null) {
         this.pos = this.kobeko.getTarget().position();
      } else {
         this.pos = this.kobeko.position();
      }

      this.kobeko.setRotationManual(true);
      this.kobeko.setHoldingWeapon(true);
   }

   public void stop() {
      this.isExecuting = false;
      this.kobeko.getNavigation().stop();
      if (this.kobeko.getCurrentAbility() == KobekoEntity.Ability.GUARD) {
         this.kobeko.setCurrentAbility(KobekoEntity.Ability.NONE);
      }

      this.kobeko.setGuardState(KobekoEntity.GuardState.NONE.ordinal());
      this.kobeko.setRotationManual(false);
      this.kobeko.tookDamageThisTick = false;
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case HOLD:
            if (this.tickCount == 1) {
               this.kobeko
                  .setTargetRotation(
                     this.kobeko.getYawFromDirection(this.kobeko.position().subtract(this.pos).normalize()) + 180.0F,
                     0.0F,
                     5,
                     KobekoEntity.TurnDirection.SHORTEST,
                     true
                  );
            }

            if (this.tickCount > 20) {
               this.isExecuting = false;
            }

            if (this.kobeko.tookDamageThisTick) {
               this.currentPhase = KobekoGuardGoal.Phase.HIT;
               this.kobeko.setGuardState(KobekoEntity.GuardState.HIT.ordinal());
               this.kobeko.tookDamageThisTick = false;
               this.tickCount = 0;
            }
            break;
         case HIT:
            if (this.tickCount == 1) {
               this.retreatVector = this.kobeko.position().subtract(this.pos).normalize().scale(0.5);
            }

            if (this.tickCount < 7) {
               this.kobeko.setDeltaMovement(this.retreatVector.x, 0.0, this.retreatVector.z);
            }

            if (this.tickCount > 7) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      HOLD,
      HIT;
   }
}
