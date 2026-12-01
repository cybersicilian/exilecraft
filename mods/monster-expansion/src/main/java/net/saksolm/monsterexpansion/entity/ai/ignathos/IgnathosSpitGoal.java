package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;

public class IgnathosSpitGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public IgnathosSpitGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.SPIT;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.SPIT;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.ignathos.startTrackingEntity(this.ignathos.getTarget(), 5, 5.0F);
      this.ignathos.setLookAt(this.ignathos.getTarget());
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.SPIT) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setRotationManual(false);
      this.ignathos.stopLooking();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount < 10) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(0.1));
      }

      if (this.tickCount == 10) {
         if (this.ignathos.getTarget() != null) {
            this.ignathos.shootFlameGlobAt(this.ignathos.getTarget());
         } else {
            this.ignathos.shootFlameGlob();
         }

         this.ignathos
            .level()
            .playSound(
               null, this.ignathos.getX(), this.ignathos.getY(), this.ignathos.getZ(), SoundEvents.FIRECHARGE_USE, this.ignathos.getSoundSource(), 2.0F, 1.0F
            );
      }

      if (this.tickCount >= 23) {
         this.isExecuting = false;
      }
   }
}
