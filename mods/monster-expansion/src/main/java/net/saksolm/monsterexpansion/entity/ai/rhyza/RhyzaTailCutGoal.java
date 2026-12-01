package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;

public class RhyzaTailCutGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RhyzaTailCutGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getCurrentStaggerState() == RhyzaEntity.StaggerState.TAIL_CUT;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentStaggerState() == RhyzaEntity.StaggerState.TAIL_CUT;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
      this.rhyza.resetPartOffsets();
      this.rhyza.setCurrentAbility(RhyzaEntity.Ability.STAGGER);
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentStaggerState() == RhyzaEntity.StaggerState.TAIL_CUT) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
         this.rhyza.setCurrentStaggerState(RhyzaEntity.StaggerState.NONE);
      }

      this.rhyza.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount > 1 && this.tickCount <= 10) {
         Vec3 retreatVector = this.rhyza.getLookAngle().scale(0.75);
         this.rhyza.setDeltaMovement(retreatVector);
      }

      if (this.tickCount > 10 && this.tickCount <= 15) {
         Vec3 retreatVector = this.rhyza.getLookAngle().scale(0.25);
         this.rhyza.setDeltaMovement(retreatVector);
      }

      if (this.tickCount == 28) {
         this.isExecuting = false;
      }
   }
}
