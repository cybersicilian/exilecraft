package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;

public class LeivekilthFindLandGoal extends Goal {
   private final LeivekilthEntity leivekilth;
   private final double speedModifier;
   private BlockPos targetLandPos;
   private int findCooldown = 0;

   public LeivekilthFindLandGoal(LeivekilthEntity pLeivekilth, double pSpeedModifier) {
      this.leivekilth = pLeivekilth;
      this.speedModifier = pSpeedModifier;
      this.setFlags(EnumSet.of(Flag.MOVE));
   }

   public boolean canUse() {
      if (!this.leivekilth.isInWater() || this.leivekilth.isAerial()) {
         return false;
      } else if (this.findCooldown > 0) {
         this.findCooldown--;
         return false;
      } else {
         return true;
      }
   }

   public boolean canContinueToUse() {
      return this.targetLandPos != null && !this.leivekilth.getNavigation().isDone() && this.leivekilth.isInWater() && !this.leivekilth.isAerial();
   }

   public void start() {
      this.targetLandPos = this.leivekilth.findNearestLand();
      if (this.targetLandPos != null) {
         this.leivekilth
            .getNavigation()
            .moveTo(
               (double)this.targetLandPos.getX(), (double)this.targetLandPos.getY(), (double)this.targetLandPos.getZ(), this.speedModifier
            );
      }
   }

   public void stop() {
      this.leivekilth.getNavigation().stop();
      this.targetLandPos = null;
      this.findCooldown = 40;
   }

   public void tick() {
   }

   public boolean requiresUpdateEveryTick() {
      return false;
   }
}
