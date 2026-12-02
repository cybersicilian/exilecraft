package net.saksolm.monsterexpansion.entity.ai;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;

public class LargeMonsterFollowOwnerGoal extends Goal {
   private final AbstractLargeMonster<?, ?> abstractLargeMonster;
   private LivingEntity owner;
   private final double speedModifier;
   private Path path;
   private int timeToRecalcPath;
   private final float stopDistance;
   private final float startDistance;

   public LargeMonsterFollowOwnerGoal(AbstractLargeMonster<?, ?> abstractLargeMonster, double speed, float startDistance, float stopDistance) {
      this.abstractLargeMonster = abstractLargeMonster;
      this.speedModifier = speed;
      this.startDistance = startDistance * startDistance;
      this.stopDistance = stopDistance * stopDistance;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      if (!this.abstractLargeMonster.isTame()
         || this.abstractLargeMonster.getTamedStance() != AbstractLargeMonster.TamedStance.FOLLOWING
         || this.abstractLargeMonster.isOrderedToSit()) {
         return false;
      } else if (this.abstractLargeMonster.isAttacking()) {
         return false;
      } else {
         LivingEntity owner = this.abstractLargeMonster.getOwner();
         if (owner == null) {
            return false;
         } else if (this.abstractLargeMonster.distanceToSqr(owner) < (double)this.startDistance) {
            return false;
         } else {
            this.owner = owner;
            return true;
         }
      }
   }

   public boolean canContinueToUse() {
      return this.abstractLargeMonster.distanceToSqr(this.owner) > (double)this.stopDistance
         && !this.abstractLargeMonster.isAttacking()
         && this.abstractLargeMonster.getOwner() != null;
   }

   public void start() {
      this.timeToRecalcPath = 0;
   }

   public void stop() {
      this.owner = null;
      this.abstractLargeMonster.getNavigation().stop();
   }

   public void tick() {
      this.timeToRecalcPath--;
      if (this.timeToRecalcPath <= 0) {
         this.timeToRecalcPath = 20;
         this.path = this.abstractLargeMonster.getNavigation().createPath(BlockPos.containing(this.owner.position()), 0);
         if (this.path.getTarget() != null && !this.path.isDone()) {
            Vec3 finalDestination = this.path.getTarget().getCenter();
            double distanceSq = this.abstractLargeMonster.distanceToSqr(finalDestination);
            if (this.abstractLargeMonster instanceof RhyzaEntity rhyza) {
               double RUN_DISTANCE_THRESHOLD_SQ = 400.0;
               boolean shouldRun = distanceSq > 400.0;
               rhyza.setRunning(shouldRun);
               float speed = shouldRun ? 1.5F : 1.0F;
               rhyza.getNavigation().moveTo(this.path, (double)speed);
            } else {
               this.abstractLargeMonster.getNavigation().moveTo(this.path, this.speedModifier);
            }
         }
      }
   }
}
