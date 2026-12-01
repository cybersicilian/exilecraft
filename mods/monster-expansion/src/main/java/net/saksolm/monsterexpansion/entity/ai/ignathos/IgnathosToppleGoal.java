package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class IgnathosToppleGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public IgnathosToppleGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.TOPPLE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.TOPPLE;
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
      if (this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.TOPPLE) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
         this.ignathos.setCurrentStaggerState(IgnathosEntity.StaggerState.NONE);
      }

      this.ignathos.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount <= 10) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(-0.4F));
      }

      if (this.tickCount == 10) {
         this.ignathos.setDeltaMovement(Vec3.ZERO);
         this.ignathos
            .level()
            .playSound(
               null,
               this.ignathos.getX(),
               this.ignathos.getY(),
               this.ignathos.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(),
               this.ignathos.getSoundSource(),
               2.0F,
               1.0F
            );
         this.ignathos.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 0.0), 2.0F, 240);
         this.ignathos.spawnGroundEffects(new Vec3(0.0, 0.0, 0.0), 4.0F, 20, 5, 1);
      }

      if (this.tickCount >= 90) {
         this.isExecuting = false;
      }
   }
}
