package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class SkrytheOrbFlyGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private Vec3 direction = Vec3.ZERO;
   private boolean isExecuting = false;

   public SkrytheOrbFlyGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.ORB_FLY;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.ORB_FLY;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.getNavigation().stop();
      this.direction = this.skrythe.position().subtract(new Vec3(0.0, 10.0, 0.0));
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.ORB_FLY) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 4) {
         this.skrythe.enableFly();
         this.skrythe.setDeltaMovement(this.skrythe.getLookAngle().scale(-2.0).add(new Vec3(0.0, 0.15, 0.0)));
      }

      if (this.tickCount == 8) {
         Vec3 spawnPos = this.skrythe.getEyePosition().add(this.skrythe.getLookAngle().scale(7.0));
         this.direction = this.direction.subtract(this.skrythe.position()).normalize();
         Vec3 movementVector = this.direction.scale(1.2);
         this.skrythe.fireDistortionOrb(spawnPos, movementVector);
      }

      if (this.tickCount > 14) {
         this.isExecuting = false;
      }
   }
}
