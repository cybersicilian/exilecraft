package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class LeivekilthAirBreathGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public LeivekilthAirBreathGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.AIR_BREATH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.AIR_BREATH;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.setRotationManual(true);
      this.leivekilth
         .level()
         .playSound(
            null,
            this.leivekilth.getX(),
            this.leivekilth.getY(),
            this.leivekilth.getZ(),
            (SoundEvent)ModSounds.LEIVEKILTH_ICE_CHARGE.get(),
            this.leivekilth.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.AIR_BREATH) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.leivekilth.stopTracking();
      this.leivekilth.toggleIceBreath(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 5) {
         this.leivekilth.startTrackingEntity(this.leivekilth.getTarget(), 100, 2.5F);
      }

      this.leivekilth
         .setDeltaMovement(
            this.leivekilth.getLookAngle().normalize().scale(0.4F).x,
            this.leivekilth.getDeltaMovement().y,
            this.leivekilth.getLookAngle().normalize().scale(0.4F).z
         );
      if (this.tickCount == 15) {
         this.leivekilth.toggleIceBreath(true);
      }

      if (this.tickCount == 50) {
         this.leivekilth.toggleIceBreath(false);
      }

      if (this.tickCount == 63) {
         this.isExecuting = false;
      }
   }
}
