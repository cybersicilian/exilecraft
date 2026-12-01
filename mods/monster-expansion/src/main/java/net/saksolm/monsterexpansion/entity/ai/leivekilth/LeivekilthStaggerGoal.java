package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class LeivekilthStaggerGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public LeivekilthStaggerGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.stopTracking();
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
      if (this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.STAGGER) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setCurrentStaggerState(LeivekilthEntity.StaggerState.NONE);
         this.leivekilth.setRotationManual(false);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount < 5) {
         this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale(-0.35F));
      }

      if (this.tickCount == 35 && !this.leivekilth.isAerial()) {
         this.isExecuting = false;
      }

      if (this.tickCount == 30 && this.leivekilth.isAerial()) {
         this.isExecuting = false;
      }
   }
}
