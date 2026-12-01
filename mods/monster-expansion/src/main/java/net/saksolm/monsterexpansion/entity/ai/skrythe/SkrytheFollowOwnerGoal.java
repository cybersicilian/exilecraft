package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.level.pathfinder.Path;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class SkrytheFollowOwnerGoal extends Goal {
   private final SkrytheEntity skrythe;
   private LivingEntity owner;
   private final double speedModifier;
   private Path path;
   private int timeToRecalcPath;
   private final float stopDistance;
   private final float startDistance;

   public SkrytheFollowOwnerGoal(SkrytheEntity skrythe, double speed, float startDistance, float stopDistance) {
      this.skrythe = skrythe;
      this.speedModifier = speed;
      this.startDistance = startDistance * startDistance;
      this.stopDistance = stopDistance * stopDistance;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      if (!this.skrythe.isTame() || this.skrythe.getTamedStance() != AbstractLargeMonster.TamedStance.FOLLOWING || this.skrythe.isOrderedToSit()) {
         return false;
      } else if (this.skrythe.isAttacking()) {
         return false;
      } else {
         LivingEntity owner = this.skrythe.getOwner();
         if (owner == null) {
            return false;
         } else if (this.skrythe.distanceToSqr(owner) < (double)this.startDistance) {
            return false;
         } else {
            this.owner = owner;
            return true;
         }
      }
   }

   public boolean canContinueToUse() {
      return this.skrythe.distanceToSqr(this.owner) > (double)this.stopDistance && !this.skrythe.isAttacking() && this.skrythe.getOwner() != null;
   }

   public void start() {
      this.timeToRecalcPath = 0;
   }

   public void stop() {
      this.owner = null;
      this.skrythe.getNavigation().stop();
   }

   public void tick() {
      this.timeToRecalcPath--;
      if (this.skrythe.isAerial()) {
         this.skrythe.getMoveControl().setWantedPosition(this.owner.getX(), this.owner.getY() + 5.0, this.owner.getZ(), this.speedModifier);
      } else if (this.timeToRecalcPath <= 0) {
         this.timeToRecalcPath = 20;
         this.skrythe.getNavigation().moveTo(this.owner.getX(), this.owner.getY(), this.owner.getZ(), this.speedModifier);
      }
   }
}
