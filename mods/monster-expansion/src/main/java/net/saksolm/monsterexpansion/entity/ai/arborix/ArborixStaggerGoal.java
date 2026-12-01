package net.saksolm.monsterexpansion.entity.ai.arborix;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixStaggerGoal extends Goal {
   private final ArborixEntity arborix;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public ArborixStaggerGoal(ArborixEntity arborix) {
      this.arborix = arborix;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.arborix.isStaggered() && !this.arborix.isSwim() && !this.arborix.isClimbing();
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.arborix.isStaggered();
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.arborix.getNavigation().stop();
      this.arborix.setDeltaMovement(Vec3.ZERO);
   }

   public void stop() {
      this.isExecuting = false;
      this.arborix.setStaggered(false);
      this.arborix.setDeltaMovement(Vec3.ZERO);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount <= 8) {
         boolean staggerRight = this.arborix.isRightStagger();
         float yRot = this.arborix.getYRot();
         float staggerAngle = staggerRight ? yRot - 90.0F : yRot + 90.0F;
         double rad = Math.toRadians((double)staggerAngle);
         double x = -Math.sin(rad) * 0.3F;
         double z = Math.cos(rad) * 0.3F;
         this.arborix.setDeltaMovement(new Vec3(x, 0.0, z));
         this.arborix.hasImpulse = true;
      }

      if (this.tickCount >= 22) {
         this.isExecuting = false;
      }
   }
}
