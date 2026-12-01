package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class RakothTurnGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private float targetYaw;
   private boolean isExecuting = false;
   private boolean right;

   public RakothTurnGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rakoth.turnTarget != null && this.rakoth.getCurrentAbility() == RakothEntity.Ability.TURN;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentAbility() == RakothEntity.Ability.TURN;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.getNavigation().stop();
      this.rakoth.setRotationManual(true);
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.targetYaw = this.rakoth.getPredictedAngle(5, this.rakoth.turnTarget);
      if (this.rakoth.isTargetOnLeft(this.rakoth.turnTarget)) {
         this.rakoth.setTurnState(RakothEntity.TurnState.LEFT.ordinal());
         this.right = false;
      } else {
         this.rakoth.setTurnState(RakothEntity.TurnState.RIGHT.ordinal());
         this.right = true;
      }
   }

   public void stop() {
      this.isExecuting = false;
      if (this.rakoth.getCurrentAbility() == RakothEntity.Ability.TURN) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
         this.rakoth.setRotationManual(false);
      }

      this.rakoth.setTurnState(SkrytheEntity.TurnState.NONE.ordinal());
      this.right = false;
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 5) {
         if (this.right) {
            this.rakoth.setTargetRotation(this.targetYaw, 0.0F, 12, AbstractLargeMonster.TurnDirection.RIGHT, true);
         } else {
            this.rakoth.setTargetRotation(this.targetYaw, 0.0F, 12, AbstractLargeMonster.TurnDirection.LEFT, true);
         }
      }

      if (this.tickCount >= 11) {
         this.isExecuting = false;
      }
   }
}
