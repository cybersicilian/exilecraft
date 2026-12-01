package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;

public class IgnathosRepositionGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private IgnathosRepositionGoal.Phase currentPhase = null;
   private float targetYaw = 0.0F;
   private Vec3 retreatDirection = Vec3.ZERO;

   public IgnathosRepositionGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.REPOSITION;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.REPOSITION;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.targetYaw = this.ignathos.getPredictedAngle(3, this.ignathos.getTarget());
      this.retreatDirection = this.ignathos.position().subtract(this.ignathos.getTarget().position()).multiply(1.0, 0.0, 1.0).normalize();
      Vec3 vecToTarget = this.ignathos.getPredictedTargetPosition(this.ignathos.getTarget(), 2).subtract(this.ignathos.position()).normalize();
      double dotProduct = vecToTarget.dot(this.ignathos.getLookAngle());
      if (dotProduct > 0.8) {
         this.currentPhase = IgnathosRepositionGoal.Phase.FRONT;
         this.ignathos.setRepositionState(IgnathosEntity.RepositionState.FRONT.ordinal());
      } else if (this.ignathos.isTargetOnLeft(this.ignathos.getTarget())) {
         this.currentPhase = IgnathosRepositionGoal.Phase.LEFT;
         this.ignathos.setRepositionState(IgnathosEntity.RepositionState.LEFT.ordinal());
      } else {
         this.currentPhase = IgnathosRepositionGoal.Phase.RIGHT;
         this.ignathos.setRepositionState(IgnathosEntity.RepositionState.RIGHT.ordinal());
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.REPOSITION) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setRepositionState(IgnathosEntity.RepositionState.NONE.ordinal());
      this.ignathos.setRotationManual(false);
      this.currentPhase = null;
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 3) {
         switch (this.currentPhase) {
            case LEFT:
               this.ignathos.setTargetRotation(this.targetYaw, 0.0F, 14, AbstractLargeMonster.TurnDirection.LEFT, true);
               break;
            case RIGHT:
               this.ignathos.setTargetRotation(this.targetYaw, 0.0F, 14, AbstractLargeMonster.TurnDirection.RIGHT, true);
               break;
            case FRONT:
               this.ignathos.setTargetRotation(this.targetYaw, 0.0F, 14, AbstractLargeMonster.TurnDirection.SHORTEST, true);
         }
      }

      if (this.tickCount >= 3 && this.tickCount < 5) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.retreatDirection.scale(1.5));
      }

      if (this.tickCount >= 5 && this.tickCount < 7) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.retreatDirection.scale(0.6F));
      }

      if (this.tickCount == 8) {
         this.isExecuting = false;
      }
   }

   private static enum Phase {
      LEFT,
      RIGHT,
      FRONT;
   }
}
