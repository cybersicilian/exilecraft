package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class SkrytheTurnGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private float targetYaw;
   private boolean isExecuting = false;
   private boolean right;

   public SkrytheTurnGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.turnTarget != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.TURN;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.TURN;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.getNavigation().stop();
      this.skrythe.setRotationManual(true);
      this.skrythe.setDeltaMovement(Vec3.ZERO);
      this.targetYaw = this.skrythe.getPredictedAngle(5, this.skrythe.turnTarget);
      if (this.skrythe.isTargetOnLeft(this.skrythe.turnTarget)) {
         this.skrythe.setTurnState(SkrytheEntity.TurnState.LEFT.ordinal());
         this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.LEFT, true);
         this.right = false;
      } else {
         this.skrythe.setTurnState(SkrytheEntity.TurnState.RIGHT.ordinal());
         this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.RIGHT, true);
         this.right = true;
      }
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.TURN) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
         this.skrythe.setRotationManual(false);
      }

      this.skrythe.setTurnState(SkrytheEntity.TurnState.NONE.ordinal());
      this.right = false;
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount >= 12) {
         this.isExecuting = false;
      }
   }
}
