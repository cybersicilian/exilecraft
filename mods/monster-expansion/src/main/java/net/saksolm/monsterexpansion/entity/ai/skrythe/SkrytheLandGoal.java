package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.level.block.state.BlockState;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class SkrytheLandGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount;
   private BlockPos landingSpot;
   private boolean isExecuting = false;

   public SkrytheLandGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.LAND;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.LAND;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.landingSpot = this.findLandingSpot();
      this.skrythe.getNavigation().stop();
      this.skrythe.setLandState(SkrytheEntity.LandState.DESCEND.ordinal());
   }

   public void stop() {
      this.isExecuting = false;
      this.landingSpot = null;
      this.skrythe.getNavigation().stop();
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.LAND) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.skrythe.setLandState(SkrytheEntity.LandState.NONE.ordinal());
      this.skrythe.disableFly();
   }

   public void tick() {
      if (this.landingSpot == null) {
         this.isExecuting = false;
      } else {
         if (this.skrythe.onGround()) {
            this.tickCount++;
            this.skrythe.setLandState(SkrytheEntity.LandState.LAND.ordinal());
            if (this.tickCount > 20) {
               this.isExecuting = false;
            }
         } else {
            this.skrythe
               .getMoveControl()
               .setWantedPosition((double)this.landingSpot.getX() + 0.5, (double)this.landingSpot.getY(), (double)this.landingSpot.getZ() + 0.5, 1.2);
            if (this.skrythe.getY() - (double)this.landingSpot.getY() < 3.0) {
               this.skrythe.setNoGravity(false);
            }
         }

         if (this.tickCount > 100) {
            this.skrythe.disableFly();
            this.isExecuting = false;
         }
      }
   }

   private BlockPos findLandingSpot() {
      MutableBlockPos mutablePos = this.skrythe.getOnPos().mutable();

      for (int i = 0; this.skrythe.getY() - (double)i > (double)this.skrythe.level().getMinBuildHeight(); i++) {
         mutablePos.set(this.skrythe.getX(), this.skrythe.getY() - (double)i, this.skrythe.getZ());
         BlockState state = this.skrythe.level().getBlockState(mutablePos);
         if (!state.isAir()) {
            return mutablePos.immutable();
         }
      }

      return null;
   }
}
