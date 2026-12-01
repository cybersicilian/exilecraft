package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class SkrytheToppleGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount;
   private SkrytheToppleGoal.Phase currentPhase;
   private boolean isAbilityAerial = false;
   private boolean isExecuting;

   public SkrytheToppleGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.TOPPLE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.TOPPLE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.setCurrentAbility(SkrytheEntity.Ability.STAGGER);
      this.skrythe.getNavigation().stop();
      this.skrythe.setDeltaMovement(Vec3.ZERO);
      this.isAbilityAerial = this.skrythe.isAerial();
      if (this.isAbilityAerial) {
         this.skrythe.setAirToppleState(SkrytheEntity.AirToppleState.START.ordinal());
         this.currentPhase = SkrytheToppleGoal.Phase.START;
      }
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.TOPPLE) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      if (this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.TOPPLE) {
         this.skrythe.setCurrentStaggerState(SkrytheEntity.StaggerState.NONE);
      }

      this.skrythe.setAirToppleState(SkrytheEntity.AirToppleState.NONE.ordinal());
      this.skrythe.disableFly();
      this.currentPhase = null;
   }

   public void tick() {
      this.tickCount++;
      this.skrythe.setCurrentAbility(SkrytheEntity.Ability.STAGGER);
      if (!this.isAbilityAerial) {
         if (this.tickCount == 1) {
            this.skrythe
               .level()
               .playSound(
                  null,
                  this.skrythe.getX(),
                  this.skrythe.getY(),
                  this.skrythe.getZ(),
                  (SoundEvent)ModSounds.SKRYTHE_GROUND_TOPPLE.get(),
                  this.skrythe.getSoundSource(),
                  3.0F,
                  1.0F
               );
         }

         if (this.tickCount == 18) {
            this.skrythe
               .level()
               .playSound(
                  null,
                  this.skrythe.getX(),
                  this.skrythe.getY(),
                  this.skrythe.getZ(),
                  (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
                  this.skrythe.getSoundSource(),
                  2.0F,
                  1.0F
               );
            this.skrythe.spawnGroundEffects(Vec3.ZERO, 7.0F, 40, 60, 10);
         }

         if (this.tickCount == 30 || this.tickCount == 50 || this.tickCount == 70 || this.tickCount == 90) {
            this.skrythe
               .level()
               .playSound(
                  null,
                  this.skrythe.getX(),
                  this.skrythe.getY(),
                  this.skrythe.getZ(),
                  (SoundEvent)ModSounds.SKRYTHE_STRUGGLE.get(),
                  this.skrythe.getSoundSource(),
                  1.0F,
                  1.0F
               );
         }

         if (this.tickCount <= 8) {
            Vec3 retreatVector = this.skrythe.getLookAngle().scale(-0.7);
            this.skrythe.setDeltaMovement(retreatVector.x, 0.0, retreatVector.z);
         }

         if (this.tickCount >= 13 && this.tickCount <= 16) {
            Vec3 retreatVector = this.skrythe.getLookAngle().scale(0.5);
            this.skrythe.setDeltaMovement(retreatVector.x, 0.0, retreatVector.z);
         }

         if (this.tickCount > 120) {
            this.isExecuting = false;
         }
      } else {
         switch (this.currentPhase) {
            case START:
               if (this.tickCount == 1) {
                  this.skrythe
                     .level()
                     .playSound(
                        null,
                        this.skrythe.getX(),
                        this.skrythe.getY(),
                        this.skrythe.getZ(),
                        (SoundEvent)ModSounds.SKRYTHE_AIR_TOPPLE.get(),
                        this.skrythe.getSoundSource(),
                        3.0F,
                        1.0F
                     );
               }

               if (this.tickCount > 5 && this.tickCount <= 13) {
                  this.skrythe.setDeltaMovement(new Vec3(0.0, -0.5, 0.0));
               }

               if (this.tickCount == 12) {
                  this.skrythe.setAirToppleState(SkrytheEntity.AirToppleState.FALL.ordinal());
                  this.currentPhase = SkrytheToppleGoal.Phase.FALL;
                  this.tickCount = 0;
               }
               break;
            case FALL:
               this.skrythe.setDeltaMovement(new Vec3(0.0, -2.0, 0.0));
               BlockPos posBelow = this.skrythe.blockPosition().below(1);
               if (!this.skrythe.level().getBlockState(posBelow).isAir()) {
                  this.skrythe.setAirToppleState(SkrytheEntity.AirToppleState.CRASH.ordinal());
                  this.skrythe.setPartOffset(this.skrythe.getHeadPart(), new Vec3(2.5, -5.0, -0.5));
                  this.currentPhase = SkrytheToppleGoal.Phase.CRASH;
                  this.tickCount = 0;
               }
               break;
            case CRASH:
               if (this.tickCount == 2) {
                  this.skrythe
                     .level()
                     .playSound(
                        null,
                        this.skrythe.getX(),
                        this.skrythe.getY(),
                        this.skrythe.getZ(),
                        (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
                        this.skrythe.getSoundSource(),
                        2.0F,
                        1.0F
                     );
                  this.skrythe.spawnGroundEffects(Vec3.ZERO, 7.0F, 40, 60, 10);
               }

               if (this.tickCount == 10 || this.tickCount == 30 || this.tickCount == 50 || this.tickCount == 70) {
                  this.skrythe
                     .level()
                     .playSound(
                        null,
                        this.skrythe.getX(),
                        this.skrythe.getY(),
                        this.skrythe.getZ(),
                        (SoundEvent)ModSounds.SKRYTHE_STRUGGLE.get(),
                        this.skrythe.getSoundSource(),
                        1.0F,
                        1.0F
                     );
               }

               if (this.tickCount == 105) {
                  this.isExecuting = false;
               }
         }
      }
   }

   private static enum Phase {
      START,
      FALL,
      CRASH;
   }
}
