package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class RhyzaToppleGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RhyzaToppleGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getCurrentStaggerState() == RhyzaEntity.StaggerState.TOPPLE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentStaggerState() == RhyzaEntity.StaggerState.TOPPLE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.setCurrentAbility(RhyzaEntity.Ability.STAGGER);
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
      this.rhyza.resetPartOffsets();
      this.rhyza
         .level()
         .playSound(
            null,
            this.rhyza.getX(),
            this.rhyza.getY(),
            this.rhyza.getZ(),
            (SoundEvent)ModSounds.RHYZA_STAGGER.get(),
            this.rhyza.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentStaggerState() == RhyzaEntity.StaggerState.TOPPLE) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
         this.rhyza.setCurrentStaggerState(RhyzaEntity.StaggerState.NONE);
      }

      this.rhyza.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount > 1 && this.tickCount <= 7) {
         Vec3 retreatVector = this.rhyza.getLookAngle().scale(-0.5);
         this.rhyza.setDeltaMovement(retreatVector);
      }

      if (this.tickCount > 7 && this.tickCount <= 9) {
         Vec3 retreatVector = this.rhyza.getLookAngle().scale(-1.5);
         this.rhyza.setDeltaMovement(retreatVector);
      }

      if (this.tickCount == 11) {
         this.rhyza
            .level()
            .playSound(
               null,
               this.rhyza.getX(),
               this.rhyza.getY(),
               this.rhyza.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(),
               this.rhyza.getSoundSource(),
               2.0F,
               1.0F
            );
         this.rhyza.spawnGroundEffects(Vec3.ZERO, 5.0F, 10, 10, 3);
      }

      if (this.tickCount > 78 && this.tickCount <= 90) {
         Vec3 retreatVector = this.rhyza.getLookAngle().scale(0.1F);
         this.rhyza.setDeltaMovement(retreatVector);
      }

      if (this.tickCount == 92) {
         this.isExecuting = false;
      }
   }
}
