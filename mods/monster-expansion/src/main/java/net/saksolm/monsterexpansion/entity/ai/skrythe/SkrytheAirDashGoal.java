package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class SkrytheAirDashGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private Vec3 direction;
   Vec3 targetPosition;
   private boolean justTurn = false;
   private SkrytheAirDashGoal.Phase currentPhase;

   public SkrytheAirDashGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_DASH;
   }

   public boolean canContinueToUse() {
      return this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_DASH && this.isExecuting;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.setDeltaMovement(Vec3.ZERO);
      if (this.skrythe.getTarget() != null && this.skrythe.getTarget().isAlive()) {
         if (this.skrythe.getRandom().nextInt(2) == 0) {
            this.targetPosition = this.skrythe.getTarget().position();
            this.justTurn = true;
         } else {
            this.targetPosition = this.getRandomPositionAroundTarget();
            this.justTurn = false;
         }

         if (this.targetPosition == null) {
            this.stop();
         } else {
            Vec3 vecToTarget = this.targetPosition.subtract(this.skrythe.position()).normalize();
            double dotProduct = vecToTarget.dot(this.skrythe.getLookAngle());
            if (dotProduct > 0.25) {
               this.currentPhase = SkrytheAirDashGoal.Phase.MOVE;
               this.skrythe.setAirDashState(SkrytheEntity.AirDashState.MOVE.ordinal());
               this.skrythe
                  .setTargetRotation(
                     this.skrythe.getYawFromDirection(this.targetPosition.subtract(this.skrythe.position())),
                     0.0F,
                     10,
                     AbstractLargeMonster.TurnDirection.SHORTEST,
                     true
                  );
            } else if (this.skrythe.isPositionOnLeft(this.targetPosition)) {
               this.currentPhase = SkrytheAirDashGoal.Phase.TURN_LEFT;
               this.skrythe.setAirDashState(SkrytheEntity.AirDashState.TURN_LEFT.ordinal());
            } else {
               this.currentPhase = SkrytheAirDashGoal.Phase.TURN_RIGHT;
               this.skrythe.setAirDashState(SkrytheEntity.AirDashState.TURN_RIGHT.ordinal());
            }

            this.skrythe.setRotationManual(true);
         }
      } else {
         this.stop();
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.skrythe.setDeltaMovement(Vec3.ZERO);
      this.currentPhase = null;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_DASH) {
         this.skrythe.setRotationManual(false);
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.skrythe.setAirDashState(SkrytheEntity.AirDashState.NONE.ordinal());
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case TURN_LEFT:
            if (this.tickCount == 1) {
               this.skrythe
                  .setTargetRotation(
                     this.skrythe.getYawFromDirection(this.targetPosition.subtract(this.skrythe.position())),
                     0.0F,
                     20,
                     AbstractLargeMonster.TurnDirection.LEFT,
                     true
                  );
               this.skrythe
                  .level()
                  .playSound(
                     null, this.skrythe.getX(), this.skrythe.getY(), this.skrythe.getZ(), SoundEvents.PHANTOM_FLAP, this.skrythe.getSoundSource(), 2.0F, 1.5F
                  );
            }

            if (!this.justTurn && this.tickCount > 12) {
               this.currentPhase = SkrytheAirDashGoal.Phase.MOVE;
               this.skrythe.setAirDashState(SkrytheEntity.AirDashState.MOVE.ordinal());
               this.tickCount = 0;
            } else if (this.justTurn && this.tickCount > 12) {
               this.currentPhase = null;
               this.isExecuting = false;
            }
            break;
         case TURN_RIGHT:
            if (this.tickCount == 1) {
               this.skrythe
                  .setTargetRotation(
                     this.skrythe.getYawFromDirection(this.targetPosition.subtract(this.skrythe.position())),
                     0.0F,
                     20,
                     AbstractLargeMonster.TurnDirection.RIGHT,
                     true
                  );
               this.skrythe
                  .level()
                  .playSound(
                     null, this.skrythe.getX(), this.skrythe.getY(), this.skrythe.getZ(), SoundEvents.PHANTOM_FLAP, this.skrythe.getSoundSource(), 2.0F, 1.5F
                  );
            }

            if (!this.justTurn && this.tickCount > 12) {
               this.currentPhase = SkrytheAirDashGoal.Phase.MOVE;
               this.skrythe.setAirDashState(SkrytheEntity.AirDashState.MOVE.ordinal());
               this.tickCount = 0;
            } else if (this.justTurn && this.tickCount > 12) {
               this.currentPhase = null;
               this.isExecuting = false;
            }
            break;
         case MOVE:
            if (this.tickCount == 1) {
               this.direction = this.targetPosition.subtract(this.skrythe.position()).normalize().scale(1.0);
               this.skrythe.setTargetRotation(this.skrythe.getYawFromDirection(this.direction), 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
            }

            if (this.tickCount > 5) {
               this.skrythe.setDeltaMovement(this.direction.x, 0.0, this.direction.z);
            }

            if (this.tickCount > 35
               || this.tickCount > 10
                  && this.skrythe.distanceToSqr(this.targetPosition.x, this.skrythe.position().y, this.targetPosition.z) <= 4.0) {
               if (this.skrythe.isTargetOnLeft(this.skrythe.getTarget())) {
                  this.currentPhase = SkrytheAirDashGoal.Phase.STOP_LEFT;
                  this.skrythe.setAirDashState(SkrytheEntity.AirDashState.STOP_LEFT.ordinal());
                  this.tickCount = 0;
               } else {
                  this.currentPhase = SkrytheAirDashGoal.Phase.STOP_RIGHT;
                  this.skrythe.setAirDashState(SkrytheEntity.AirDashState.STOP_RIGHT.ordinal());
                  this.tickCount = 0;
               }
            }
            break;
         case STOP_LEFT:
            if (this.tickCount == 1) {
               this.skrythe.setTargetRotation(this.skrythe.getPredictedAngle(10), 0.0F, 20, AbstractLargeMonster.TurnDirection.LEFT, true);
            }

            if (this.tickCount == 5) {
               this.skrythe
                  .level()
                  .playSound(
                     null, this.skrythe.getX(), this.skrythe.getY(), this.skrythe.getZ(), SoundEvents.ENDER_DRAGON_FLAP, this.skrythe.getSoundSource(), 2.0F, 0.8F
                  );
            }

            if (this.tickCount > 12) {
               this.isExecuting = false;
            }
            break;
         case STOP_RIGHT:
            if (this.tickCount == 1) {
               this.skrythe.setTargetRotation(this.skrythe.getPredictedAngle(10), 0.0F, 20, AbstractLargeMonster.TurnDirection.RIGHT, true);
            }

            if (this.tickCount == 5) {
               this.skrythe
                  .level()
                  .playSound(
                     null, this.skrythe.getX(), this.skrythe.getY(), this.skrythe.getZ(), SoundEvents.ENDER_DRAGON_FLAP, this.skrythe.getSoundSource(), 2.0F, 0.8F
                  );
            }

            if (this.tickCount > 12) {
               this.isExecuting = false;
            }
      }
   }

   private Vec3 getRandomPositionAroundTarget() {
      LivingEntity target = this.skrythe.getTarget();
      if (target == null) {
         return null;
      } else {
         double minRadius = 10.0;
         double maxRadius = 12.0;
         double randomRadius = minRadius + this.skrythe.getRandom().nextDouble() * (maxRadius - minRadius);
         Vec3 toTargetVec = this.skrythe.position().vectorTo(target.position());
         double angleToTarget = Mth.atan2(toTargetVec.z, toTargetVec.x);
         boolean isTargetOnLeft = this.skrythe.isPositionOnLeft(target.position());
         double sideOffsetAngle = isTargetOnLeft ? Math.PI / 2 : -Math.PI / 2;
         double randomAngleSpread = (this.skrythe.getRandom().nextDouble() - 0.5) * (Math.PI * 2.0 / 3.0);
         double finalAngle = angleToTarget + sideOffsetAngle + randomAngleSpread;
         double offsetX = Math.cos(finalAngle) * randomRadius;
         double offsetZ = Math.sin(finalAngle) * randomRadius;
         return target.position().add(offsetX, 0.0, offsetZ);
      }
   }

   private static enum Phase {
      TURN_LEFT,
      TURN_RIGHT,
      MOVE,
      STOP_LEFT,
      STOP_RIGHT;
   }
}
