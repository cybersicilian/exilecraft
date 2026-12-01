package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;

public class LeivekilthTurnGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private float targetYaw;
   private boolean isExecuting = false;
   private boolean right;

   public LeivekilthTurnGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.turnTarget != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.TURN;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.TURN;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.getNavigation().stop();
      this.leivekilth.setRotationManual(true);
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.targetYaw = this.leivekilth.getPredictedAngle(5, this.leivekilth.turnTarget);
      if (this.leivekilth.isTargetOnLeft(this.leivekilth.turnTarget)) {
         this.leivekilth.setTurnState(LeivekilthEntity.TurnState.LEFT.ordinal());
         this.right = false;
      } else {
         this.leivekilth.setTurnState(LeivekilthEntity.TurnState.RIGHT.ordinal());
         this.right = true;
      }
   }

   public void stop() {
      this.isExecuting = false;
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.TURN) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.leivekilth.setTurnState(LeivekilthEntity.TurnState.NONE.ordinal());
      this.right = false;
   }

   public void tick() {
      this.tickCount++;
      if (this.right) {
         if (this.tickCount == 5) {
            this.leivekilth.setTargetRotation(this.targetYaw, 0.0F, 12, AbstractLargeMonster.TurnDirection.RIGHT, true);
         }
      } else if (this.tickCount == 5) {
         this.leivekilth.setTargetRotation(this.targetYaw, 0.0F, 12, AbstractLargeMonster.TurnDirection.LEFT, true);
      }

      if (this.tickCount >= 10) {
         this.isExecuting = false;
      }
   }
}
