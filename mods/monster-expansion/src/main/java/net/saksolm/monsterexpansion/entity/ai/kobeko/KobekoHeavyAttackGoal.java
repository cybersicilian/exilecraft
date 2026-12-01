package net.saksolm.monsterexpansion.entity.ai.kobeko;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class KobekoHeavyAttackGoal extends Goal {
   private KobekoEntity kobeko;
   private int tickCount = 0;
   private KobekoHeavyAttackGoal.Phase currentPhase;
   private Vec3 pos;
   private boolean isExecuting = false;

   public KobekoHeavyAttackGoal(KobekoEntity kobeko) {
      this.kobeko = kobeko;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.kobeko.getTarget() != null && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.HEAVY_ATTACK;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.HEAVY_ATTACK;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.kobeko.getNavigation().stop();
      this.currentPhase = KobekoHeavyAttackGoal.Phase.START;
      this.kobeko.setHeavyAttackState(KobekoEntity.HeavyAttackState.START.ordinal());
      if (this.kobeko.getTarget() != null) {
         this.pos = this.kobeko.getTarget().position();
      } else {
         this.pos = this.kobeko.position();
      }

      this.kobeko.setHoldingWeapon(true);
   }

   public void stop() {
      this.isExecuting = false;
      this.kobeko.getNavigation().stop();
      if (this.kobeko.getCurrentAbility() == KobekoEntity.Ability.HEAVY_ATTACK) {
         this.kobeko.setCurrentAbility(KobekoEntity.Ability.NONE);
      }

      this.kobeko.setHeavyAttackState(KobekoEntity.HeavyAttackState.NONE.ordinal());
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case START:
            this.kobeko.getNavigation().moveTo(this.pos.x, this.pos.y, this.pos.z, 1.0);
            if (this.tickCount > 3) {
               this.currentPhase = KobekoHeavyAttackGoal.Phase.CHARGE;
               this.kobeko.setHeavyAttackState(KobekoEntity.HeavyAttackState.CHARGE.ordinal());
               this.tickCount = 0;
               this.kobeko.getNavigation().stop();
            }
            break;
         case CHARGE:
            if (this.kobeko.getTarget() != null) {
               this.pos = this.kobeko.getTarget().position();
            } else {
               this.pos = this.kobeko.position();
            }

            this.kobeko.getNavigation().moveTo(this.pos.x, this.pos.y, this.pos.z, 1.0);
            if (this.tickCount > 60 || this.kobeko.distanceToSqr(this.pos) < 9.0) {
               this.currentPhase = KobekoHeavyAttackGoal.Phase.HIT;
               this.kobeko.setHeavyAttackState(KobekoEntity.HeavyAttackState.HIT.ordinal());
               this.kobeko.getNavigation().stop();
               this.tickCount = 0;
            }
            break;
         case HIT:
            if (this.tickCount == 2) {
               this.kobeko.setDeltaMovement(this.kobeko.getDeltaMovement().x, 0.25, this.kobeko.getDeltaMovement().z);
            }

            if (this.tickCount == 7 && this.kobeko.getTarget() != null) {
               this.kobeko.doHurtTarget(this.kobeko.getTarget());
            }

            if (this.tickCount > 11) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      START,
      CHARGE,
      HIT;
   }
}
