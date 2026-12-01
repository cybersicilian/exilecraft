package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;

public class IgnathosTurnGoal extends Goal {
   private IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private boolean right;
   private float targetYaw;

   public IgnathosTurnGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.TURN;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.TURN;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.targetYaw = this.ignathos.getPredictedAngle(5, this.ignathos.getTarget());
      if (this.ignathos.isTargetOnLeft(this.ignathos.getTarget())) {
         this.ignathos.setTurnState(IgnathosEntity.TurnState.LEFT.ordinal());
         this.right = false;
      } else {
         this.ignathos.setTurnState(IgnathosEntity.TurnState.RIGHT.ordinal());
         this.right = true;
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.TURN) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setTurnState(IgnathosEntity.TurnState.NONE.ordinal());
      this.ignathos.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 2) {
         if (this.right) {
            this.ignathos.setTargetRotation(this.targetYaw, 0.0F, 10, AbstractLargeMonster.TurnDirection.RIGHT, true);
         } else {
            this.ignathos.setTargetRotation(this.targetYaw, 0.0F, 10, AbstractLargeMonster.TurnDirection.LEFT, true);
         }
      }

      if (this.tickCount == 6) {
         this.isExecuting = false;
      }
   }
}
