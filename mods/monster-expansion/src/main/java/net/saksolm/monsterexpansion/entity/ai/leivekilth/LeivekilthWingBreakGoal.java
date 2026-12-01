package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class LeivekilthWingBreakGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public LeivekilthWingBreakGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER_RIGHT
         || this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER_LEFT;
   }

   public boolean canContinueToUse() {
      return this.isExecuting
         && (
            this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER_RIGHT
               || this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER_LEFT
         );
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.getNavigation().stop();
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.leivekilth.setRotationManual(true);
      this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.STAGGER);
      this.leivekilth
         .level()
         .playSound(
            null,
            this.leivekilth.getX(),
            this.leivekilth.getY(),
            this.leivekilth.getZ(),
            (SoundEvent)ModSounds.LEIVEKILTH_STAGGER.get(),
            this.leivekilth.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER_RIGHT
         || this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER_LEFT) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setCurrentStaggerState(LeivekilthEntity.StaggerState.NONE);
         this.leivekilth.setRotationManual(false);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER_RIGHT) {
         Vec3 retreatVector = this.leivekilth.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).scale(0.25);
         if (this.tickCount < 6) {
            this.leivekilth.setDeltaMovement(retreatVector.add(retreatVector));
         }

         if (this.tickCount == 10) {
            this.leivekilth.setTargetRotation(this.leivekilth.yBodyRot + 90.0F, 0.0F, 32, AbstractLargeMonster.TurnDirection.RIGHT, true);
         }
      } else if (this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER_LEFT) {
         Vec3 retreatVectorx = this.leivekilth.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).scale(-0.25);
         if (this.tickCount < 6) {
            this.leivekilth.setDeltaMovement(retreatVectorx.add(retreatVectorx));
         }

         if (this.tickCount == 10) {
            this.leivekilth.setTargetRotation(this.leivekilth.yBodyRot - 90.0F, 0.0F, 32, AbstractLargeMonster.TurnDirection.LEFT, true);
         }
      }

      if (this.tickCount >= 30 && !this.leivekilth.isAerial()) {
         this.isExecuting = false;
      }
   }
}
