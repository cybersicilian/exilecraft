package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class IgnathosMegaSpitGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private LivingEntity shootTarget;

   public IgnathosMegaSpitGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.MEGA_SPIT;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.MEGA_SPIT;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.ignathos.startTrackingEntity(this.ignathos.getTarget(), 5, 5.0F);
      this.ignathos.setLookAt(this.ignathos.getTarget());
      this.shootTarget = this.ignathos.getTarget();
      if (this.shootTarget == null) {
         this.stop();
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.MEGA_SPIT) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setRotationManual(false);
      this.ignathos.stopLooking();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount <= 12) {
         this.ignathos.setLookAt(this.shootTarget);
      }

      if (this.tickCount >= 10 && this.tickCount <= 12) {
         this.ignathos.setDeltaMovement(this.ignathos.getLookAngle().normalize().scale(0.1F).add(new Vec3(0.0, 0.25, 0.0)));
      }

      if (this.tickCount == 12) {
         this.ignathos.shootBigFlameGlobAt(this.shootTarget);
         this.ignathos.stopLooking();
      }

      if (this.tickCount == 37) {
         this.ignathos.setLookAt(this.shootTarget);
      }

      if (this.tickCount == 41) {
         this.ignathos
            .level()
            .playSound(
               null,
               this.ignathos.getX(),
               this.ignathos.getY(),
               this.ignathos.getZ(),
               (SoundEvent)ModSounds.IGNATHOS_GROWL1.get(),
               this.ignathos.getSoundSource(),
               3.0F,
               1.0F
            );
      }

      if (this.tickCount >= 63) {
         this.isExecuting = false;
      }
   }
}
