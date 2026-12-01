package net.saksolm.monsterexpansion.entity.ai.kobeko;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class KobekoFollowOwnerGoal extends Goal {
   private final KobekoEntity kobeko;
   private LivingEntity owner;
   private final double speedModifier;
   private final PathNavigation navigation;
   private int timeToRecalcPath;
   private final float maxDistSqr;
   private final float minDistSqr;
   private float oldWaterCost;

   public KobekoFollowOwnerGoal(KobekoEntity kobeko, double speed, float maxDist, float minDist) {
      this.kobeko = kobeko;
      this.speedModifier = speed;
      this.navigation = kobeko.getNavigation();
      this.maxDistSqr = maxDist * maxDist;
      this.minDistSqr = minDist * minDist;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      if (!this.kobeko.isTame()) {
         return false;
      } else if (this.kobeko.getTamedStance() != KobekoEntity.TamedStance.FOLLOWING) {
         return false;
      } else {
         LivingEntity livingentity = this.kobeko.getOwner();
         if (livingentity == null) {
            return false;
         } else if (!this.kobeko.level().isLoaded(livingentity.blockPosition())) {
            return false;
         } else {
            this.owner = livingentity;
            return this.kobeko.distanceToSqr(this.owner) > (double)this.minDistSqr;
         }
      }
   }

   public boolean canContinueToUse() {
      return this.navigation.isDone()
         ? this.kobeko.distanceToSqr(this.owner) > (double)this.minDistSqr
         : this.kobeko.getTamedStance() == KobekoEntity.TamedStance.FOLLOWING;
   }

   public void start() {
      this.timeToRecalcPath = 0;
      this.oldWaterCost = this.kobeko.getPathfindingMalus(BlockPathTypes.WATER);
      this.kobeko.setPathfindingMalus(BlockPathTypes.WATER, 0.0F);
   }

   public void stop() {
      this.owner = null;
      this.navigation.stop();
      this.kobeko.setPathfindingMalus(BlockPathTypes.WATER, this.oldWaterCost);
   }

   public void tick() {
      this.kobeko.getLookControl().setLookAt(this.owner, 10.0F, (float)this.kobeko.getMaxHeadXRot());
      if (--this.timeToRecalcPath <= 0) {
         this.timeToRecalcPath = this.adjustedTickDelay(10);
         if (this.kobeko.distanceToSqr(this.owner) >= (double)this.maxDistSqr) {
            if (this.kobeko.getTarget() == null) {
               this.robustTeleport();
            }
         } else {
            this.navigation.moveTo(this.owner, this.speedModifier);
         }
      }
   }

   private void robustTeleport() {
      BlockPos ownerPos = this.owner.blockPosition();
      if (this.kobeko.level().isLoaded(ownerPos)) {
         for (int i = 0; i < 10; i++) {
            int j = this.kobeko.getRandom().nextInt(5) - 2;
            int k = this.kobeko.getRandom().nextInt(5) - 2;
            int l = this.kobeko.getRandom().nextInt(5) - 2;
            BlockPos targetFloorPos = ownerPos.offset(j, k, l);
            if (this.isSafeTeleportTarget(targetFloorPos)) {
               this.kobeko
                  .teleportTo((double)targetFloorPos.getX() + 0.5, (double)targetFloorPos.getY() + 1.0, (double)targetFloorPos.getZ() + 0.5);
               this.navigation.stop();
               return;
            }
         }
      }
   }

   private boolean isSafeTeleportTarget(BlockPos pos) {
      Level level = this.kobeko.level();
      BlockPos airPos1 = pos.above();
      BlockPos airPos2 = pos.above(2);
      BlockPos airPos3 = pos.above(3);
      return level.getBlockState(pos).isSolid()
         && !level.getBlockState(airPos1).isSolid()
         && !level.getBlockState(airPos2).isSolid()
         && !level.getBlockState(airPos3).isSolid();
   }
}
