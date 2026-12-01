package net.saksolm.monsterexpansion.entity.ai.arborix;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixWanderGoal extends Goal {
   private final ArborixEntity arborix;
   private final double speedModifier;
   private final int wanderInterval;
   private Vec3 wanderTarget = null;
   private int cooldown = 0;

   public ArborixWanderGoal(ArborixEntity arborix, double speedModifier, int wanderInterval) {
      this.arborix = arborix;
      this.speedModifier = speedModifier;
      this.wanderInterval = wanderInterval;
      this.setFlags(EnumSet.of(Flag.MOVE));
   }

   public boolean canUse() {
      if (this.arborix.isVehicle()) {
         return false;
      } else {
         if (this.arborix.isTame() && this.arborix.getOwner() != null) {
            double distSq = this.arborix.distanceToSqr(this.arborix.getOwner());
            if (distSq > 25.0) {
               return false;
            }
         }

         if (--this.cooldown > 0) {
            return false;
         } else {
            this.cooldown = this.wanderInterval;
            Vec3 target = DefaultRandomPos.getPos(this.arborix, 10, 7);
            if (target == null) {
               return false;
            } else {
               this.wanderTarget = target;
               return true;
            }
         }
      }
   }

   public boolean canContinueToUse() {
      return !this.arborix.isVehicle() && this.wanderTarget != null ? !this.arborix.getNavigation().isDone() : false;
   }

   public void start() {
      if (this.wanderTarget != null) {
         BlockPos targetPos = BlockPos.containing(this.wanderTarget);
         this.arborix.getNavigation().moveTo(this.wanderTarget.x, this.wanderTarget.y, this.wanderTarget.z, this.speedModifier);
         this.arborix.setHasMomentum(true);
      }
   }

   public void stop() {
      this.arborix.getNavigation().stop();
      this.arborix.setHasMomentum(false);
      this.wanderTarget = null;
   }

   public void tick() {
   }
}
