package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;

public class IgnathosDashGoal extends Goal {
   private IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private boolean right;

   public IgnathosDashGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.DASH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.DASH;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      if (this.ignathos.isTargetOnLeft(this.ignathos.getTarget())) {
         this.ignathos.setDashState(IgnathosEntity.DashState.LEFT.ordinal());
         this.right = false;
      } else {
         this.ignathos.setDashState(IgnathosEntity.DashState.RIGHT.ordinal());
         this.right = true;
      }

      this.ignathos.startTrackingEntity(this.ignathos.getTarget(), 15, 7.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.DASH) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setDashState(IgnathosEntity.DashState.NONE.ordinal());
      this.ignathos.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.right) {
         if (this.tickCount > 3 && this.tickCount < 7) {
            this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().cross(new Vec3(0.0, 1.0, 0.0)).scale(1.5));
         }

         if (this.tickCount > 7 && this.tickCount < 10) {
            this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().cross(new Vec3(0.0, 1.0, 0.0)).scale(0.15F));
         }
      } else {
         if (this.tickCount > 3 && this.tickCount < 7) {
            this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().cross(new Vec3(0.0, 1.0, 0.0)).scale(-1.5));
         }

         if (this.tickCount > 7 && this.tickCount < 10) {
            this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().cross(new Vec3(0.0, 1.0, 0.0)).scale(-0.15F));
         }
      }

      if (this.tickCount == 10) {
         this.isExecuting = false;
      }
   }
}
