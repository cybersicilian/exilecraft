package net.saksolm.monsterexpansion.entity.ai;

import java.util.EnumSet;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

public class LargeMonsterEscapeWaterGoal extends Goal {
   private static final int HORIZONTAL_RADIUS = 20;
   private static final int VERTICAL_RADIUS = 10;
   private final PathfinderMob mob;
   private final double speedModifier;
   private Vec3 targetPos;

   public LargeMonsterEscapeWaterGoal(PathfinderMob mob, double speedModifier) {
      this.mob = mob;
      this.speedModifier = speedModifier;
      this.setFlags(EnumSet.of(Flag.MOVE));
   }

   public boolean canUse() {
      if (!this.mob.isInWater()) {
         return false;
      } else if (this.mob.getTarget() != null) {
         return false;
      } else {
         if (this.mob instanceof AbstractLargeMonster<?, ?> largeMonster && largeMonster.isAttacking()) {
            return false;
         }

         Vec3 pos = LandRandomPos.getPos(this.mob, 20, 10);
         if (pos == null) {
            return false;
         } else {
            this.targetPos = pos;
            return true;
         }
      }
   }

   public boolean canContinueToUse() {
      if (!this.mob.isInWater()) {
         return false;
      } else if (this.mob.getTarget() != null) {
         return false;
      } else {
         if (this.mob instanceof AbstractLargeMonster<?, ?> largeMonster && largeMonster.isAttacking()) {
            return false;
         }

         return !this.mob.getNavigation().isDone();
      }
   }

   public void start() {
      this.mob.getNavigation().moveTo(this.targetPos.x, this.targetPos.y, this.targetPos.z, this.speedModifier);
   }
}
