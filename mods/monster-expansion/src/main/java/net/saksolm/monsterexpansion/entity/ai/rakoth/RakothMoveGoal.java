package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;

public class RakothMoveGoal extends Goal {
   private final RakothEntity rakoth;
   private boolean isExecuting = false;
   private final double speedModifier;
   private final float stopDistanceSqr;
   private int timeoutTicks;

   public RakothMoveGoal(RakothEntity rakoth, double speedModifier, float stopDistance) {
      this.rakoth = rakoth;
      this.speedModifier = speedModifier;
      this.stopDistanceSqr = stopDistance * stopDistance;
      this.setFlags(EnumSet.of(Flag.MOVE));
   }

   public boolean canUse() {
      return this.rakoth.getCurrentAbility() == RakothEntity.Ability.MOVE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentAbility() == RakothEntity.Ability.MOVE;
   }

   public void start() {
      this.isExecuting = true;
      this.timeoutTicks = 0;
      LivingEntity target = this.rakoth.getTarget();
      if (target == null) {
         this.stop();
      } else {
         double angle = this.rakoth.getRandom().nextDouble() * 2.0 * Math.PI;
         double distance = 8.0 + this.rakoth.getRandom().nextDouble() * 7.0;
         double offsetX = Math.cos(angle) * distance;
         double offsetZ = Math.sin(angle) * distance;
         Vec3 targetPos = target.position();
         BlockPos dest = BlockPos.containing(targetPos.x + offsetX, targetPos.y, targetPos.z + offsetZ);
         this.rakoth.getNavigation().moveTo((double)dest.getX(), (double)dest.getY(), (double)dest.getZ(), this.speedModifier);
      }
   }

   public void tick() {
      this.timeoutTicks++;
      LivingEntity target = this.rakoth.getTarget();
      if (target != null && target.isAlive()) {
         double distToTargetSqr = this.rakoth.distanceToSqr(target);
         if (distToTargetSqr < (double)this.stopDistanceSqr) {
            this.stop();
         } else if (this.rakoth.getNavigation().isDone()) {
            this.stop();
         } else if (this.timeoutTicks > 60) {
            this.stop();
         }
      } else {
         this.stop();
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.rakoth.getNavigation().stop();
      if (this.rakoth.getCurrentAbility() == RakothEntity.Ability.MOVE) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }
   }
}
