package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class IgnathosStaggerGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public IgnathosStaggerGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.STAGGER;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.STAGGER;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.setCurrentAbility(IgnathosEntity.Ability.STAGGER);
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.ignathos.resetPartOffsets();
      this.ignathos
         .level()
         .playSound(
            null,
            this.ignathos.getX(),
            this.ignathos.getY(),
            this.ignathos.getZ(),
            (SoundEvent)ModSounds.GENERIC_PART_BREAK.get(),
            this.ignathos.getSoundSource(),
            2.0F,
            1.0F
         );
      this.ignathos
         .level()
         .playSound(
            null,
            this.ignathos.getX(),
            this.ignathos.getY(),
            this.ignathos.getZ(),
            (SoundEvent)ModSounds.IGNATHOS_STAGGER.get(),
            this.ignathos.getSoundSource(),
            3.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.STAGGER) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
         this.ignathos.setCurrentStaggerState(IgnathosEntity.StaggerState.NONE);
      }

      this.ignathos.setRotationManual(false);
      this.ignathos.stopLooking();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount <= 7) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(-0.7F));
      }

      if (this.tickCount == 7) {
         this.ignathos.setDeltaMovement(Vec3.ZERO);
      }

      if (this.tickCount == 15) {
         this.ignathos.setLookAt(this.ignathos.getTarget());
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

      if (this.tickCount >= 33) {
         this.isExecuting = false;
      }
   }
}
