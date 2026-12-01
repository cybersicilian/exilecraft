package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;

public class LeivekilthWanderSwimGoal extends Goal {
   private final LeivekilthEntity leivekilth;
   private final double speedModifier;
   private Vec3 targetPos;

   public LeivekilthWanderSwimGoal(LeivekilthEntity pLeivekilth, double pSpeedModifier) {
      this.leivekilth = pLeivekilth;
      this.speedModifier = pSpeedModifier;
      this.setFlags(EnumSet.of(Flag.MOVE));
   }

   public boolean canUse() {
      return this.leivekilth.isInWater() && !this.leivekilth.isAerial();
   }

   public boolean canContinueToUse() {
      return !this.leivekilth.getNavigation().isDone();
   }

   public void start() {
      this.targetPos = BehaviorUtils.getRandomSwimmablePos(this.leivekilth, 15, 10);
      if (this.targetPos != null) {
         this.leivekilth.getNavigation().moveTo(this.targetPos.x, this.targetPos.y, this.targetPos.z, this.speedModifier);
      }
   }

   public void stop() {
      this.leivekilth.getNavigation().stop();
      this.targetPos = null;
   }
}
