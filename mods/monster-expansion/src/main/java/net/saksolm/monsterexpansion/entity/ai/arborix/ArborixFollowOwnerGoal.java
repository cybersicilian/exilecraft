package net.saksolm.monsterexpansion.entity.ai.arborix;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixFollowOwnerGoal extends Goal {
   private final ArborixEntity arborix;
   private LivingEntity owner;
   private final float startDistanceSq;
   private final float stopDistanceSq;
   private final float teleportDistanceSq;
   private int recalculatePathDelay = 0;

   public ArborixFollowOwnerGoal(ArborixEntity arborix, float startDistance, float stopDistance, float teleportDistance) {
      this.arborix = arborix;
      this.startDistanceSq = startDistance * startDistance;
      this.stopDistanceSq = stopDistance * stopDistance;
      this.teleportDistanceSq = teleportDistance * teleportDistance;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      if (this.arborix.isTame() && !this.arborix.isVehicle()) {
         LivingEntity owner = this.arborix.getOwner();
         if (owner == null) {
            return false;
         } else {
            double distanceSq = this.arborix.distanceToSqr(owner);
            if (distanceSq < (double)this.startDistanceSq) {
               return false;
            } else {
               this.owner = owner;
               return true;
            }
         }
      } else {
         return false;
      }
   }

   public boolean canContinueToUse() {
      if (!this.arborix.isVehicle() && this.owner != null && this.owner.isAlive()) {
         double distanceSq = this.arborix.distanceToSqr(this.owner);
         return distanceSq > (double)this.stopDistanceSq;
      } else {
         return false;
      }
   }

   public void start() {
      this.recalculatePathDelay = 0;
      this.arborix.setMountState(0);
   }

   public void stop() {
      this.arborix.getNavigation().stop();
      this.arborix.setDeltaMovement(0.0, 0.0, 0.0);
      this.owner = null;
   }

   public void tick() {
      if (this.owner != null) {
         double distanceSq = this.arborix.distanceToSqr(this.owner);
         if (distanceSq > (double)this.teleportDistanceSq) {
            this.teleportToOwner();
         } else {
            if (--this.recalculatePathDelay <= 0) {
               this.recalculatePathDelay = 10;
               this.arborix.getNavigation().moveTo(this.owner, 1.0);
            }
         }
      }
   }

   private void teleportToOwner() {
      BlockPos ownerPos = this.owner.blockPosition();

      for (int i = 0; i < 10; i++) {
         int offsetX = this.randomIntInclusive(-3, 3);
         int offsetZ = this.randomIntInclusive(-3, 3);
         BlockPos targetPos = ownerPos.offset(offsetX, 0, offsetZ);
         if (this.arborix.level().getBlockState(targetPos.below()).isSolid() && this.arborix.level().getBlockState(targetPos).isAir()) {
            this.arborix.teleportTo((double)targetPos.getX() + 0.5, (double)targetPos.getY(), (double)targetPos.getZ() + 0.5);
            this.arborix.getNavigation().stop();
            return;
         }
      }
   }

   private int randomIntInclusive(int min, int max) {
      return this.arborix.getRandom().nextInt(max - min + 1) + min;
   }
}
