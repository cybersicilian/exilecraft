package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;

public class LeivekilthAirBombardGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private boolean targetBelow = false;
   private LeivekilthAirBombardGoal.Phase currentPhase;

   public LeivekilthAirBombardGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.AIR_BOMBARD;
   }

   public boolean canContinueToUse() {
      return this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.AIR_BOMBARD && this.isExecuting;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getTarget() != null && this.leivekilth.getTarget().isAlive()) {
         Vec3 targetPosition = new Vec3(
            this.leivekilth.getTarget().position().x, this.leivekilth.position().y, this.leivekilth.getTarget().position().z
         );
         Vec3 vecToTarget = targetPosition.subtract(this.leivekilth.position()).normalize();
         double dotProduct = vecToTarget.dot(this.leivekilth.getLookAngle());
         if (dotProduct > 0.25) {
            this.currentPhase = LeivekilthAirBombardGoal.Phase.START;
            this.leivekilth.setAirBombardState(LeivekilthEntity.AirBombardState.START.ordinal());
         } else if (this.leivekilth.isPositionOnLeft(targetPosition)) {
            this.currentPhase = LeivekilthAirBombardGoal.Phase.TURN_LEFT;
            this.leivekilth.setAirBombardState(LeivekilthEntity.AirBombardState.TURN_LEFT.ordinal());
         } else {
            this.currentPhase = LeivekilthAirBombardGoal.Phase.TURN_RIGHT;
            this.leivekilth.setAirBombardState(LeivekilthEntity.AirBombardState.TURN_RIGHT.ordinal());
         }

         this.leivekilth.setRotationManual(true);
         this.targetBelow = false;
      } else {
         this.stop();
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.currentPhase = null;
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.AIR_BOMBARD) {
         this.leivekilth.setRotationManual(false);
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
      }

      this.leivekilth.setAirBombardState(LeivekilthEntity.AirBombardState.NONE.ordinal());
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case TURN_LEFT:
            if (this.tickCount == 4) {
               this.leivekilth.setTargetRotation(this.leivekilth.getPredictedAngle(1), 0.0F, 20, AbstractLargeMonster.TurnDirection.LEFT, true);
            }

            if (this.tickCount >= 13) {
               this.currentPhase = LeivekilthAirBombardGoal.Phase.START;
               this.leivekilth.setAirBombardState(LeivekilthEntity.AirBombardState.START.ordinal());
               this.tickCount = 0;
            }
            break;
         case TURN_RIGHT:
            if (this.tickCount == 4) {
               this.leivekilth.setTargetRotation(this.leivekilth.getPredictedAngle(1), 0.0F, 20, AbstractLargeMonster.TurnDirection.RIGHT, true);
            }

            if (this.tickCount >= 13) {
               this.currentPhase = LeivekilthAirBombardGoal.Phase.START;
               this.leivekilth.setAirBombardState(LeivekilthEntity.AirBombardState.START.ordinal());
               this.tickCount = 0;
            }
            break;
         case START:
            if (this.tickCount == 1) {
               this.leivekilth.startTrackingEntity(this.leivekilth.getTarget(), 150, 2.5F);
            }

            if (this.tickCount >= 10) {
               this.leivekilth
                  .setDeltaMovement(
                     this.leivekilth.getLookAngle().normalize().scale(0.5).x,
                     this.leivekilth.getDeltaMovement().y,
                     this.leivekilth.getLookAngle().normalize().scale(0.5).z
                  );
            }

            if (this.tickCount >= 16) {
               this.currentPhase = LeivekilthAirBombardGoal.Phase.GLIDE;
               this.leivekilth.setAirBombardState(LeivekilthEntity.AirBombardState.GLIDE.ordinal());
               this.tickCount = 0;
            }
            break;
         case GLIDE:
            if (this.tickCount % 5 == 0) {
               this.leivekilth.spawnBombardmentGlobs();
            }

            this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale(0.5));
            if (this.leivekilth.isTargetInOrientedBox(this.leivekilth.getTarget(), new Vec3(0.0, -5.0, 0.0), 8.0, 30.0, 8.0)) {
               this.leivekilth.stopTracking();
               this.targetBelow = true;
            }

            if (this.targetBelow && this.tickCount >= 20) {
               this.currentPhase = LeivekilthAirBombardGoal.Phase.STOP;
               this.leivekilth.setAirBombardState(LeivekilthEntity.AirBombardState.STOP.ordinal());
               this.tickCount = 0;
            }

            if (this.tickCount >= 60) {
               this.currentPhase = LeivekilthAirBombardGoal.Phase.STOP;
               this.leivekilth.setAirBombardState(LeivekilthEntity.AirBombardState.STOP.ordinal());
               this.tickCount = 0;
            }
            break;
         case STOP:
            if (this.tickCount >= 7) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      TURN_LEFT,
      TURN_RIGHT,
      START,
      GLIDE,
      STOP;
   }
}
