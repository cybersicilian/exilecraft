package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class SkrytheWingBreakGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private SkrytheWingBreakGoal.Phase currentPhase;
   private boolean isExecuting = false;

   public SkrytheWingBreakGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.LEFT_STAGGER
         || this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.RIGHT_STAGGER;
   }

   public boolean canContinueToUse() {
      return this.canUse() && this.isExecuting;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      if (this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.LEFT_STAGGER) {
         this.currentPhase = SkrytheWingBreakGoal.Phase.LEFT;
      } else if (this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.RIGHT_STAGGER) {
         this.currentPhase = SkrytheWingBreakGoal.Phase.RIGHT;
      }

      this.skrythe.setCurrentAbility(SkrytheEntity.Ability.STAGGER);
      this.skrythe
         .level()
         .playSound(
            null,
            this.skrythe.getX(),
            this.skrythe.getY(),
            this.skrythe.getZ(),
            (SoundEvent)ModSounds.SKRYTHE_WING_BREAK.get(),
            this.skrythe.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      switch (this.currentPhase) {
         case LEFT:
            if (this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.LEFT_STAGGER) {
               this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
               this.skrythe.setCurrentStaggerState(SkrytheEntity.StaggerState.NONE);
            }
         case RIGHT:
            if (this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.RIGHT_STAGGER) {
               this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
               this.skrythe.setCurrentStaggerState(SkrytheEntity.StaggerState.NONE);
            }
         default:
            this.currentPhase = null;
      }
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case LEFT:
            if (!this.skrythe.isAerial()) {
               Vec3 retreatVectorxx = this.skrythe.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).scale(-0.25);
               if (this.tickCount < 10) {
                  this.skrythe.setDeltaMovement(retreatVectorxx.add(retreatVectorxx));
               }

               if (this.tickCount == 12) {
                  this.skrythe
                     .level()
                     .playSound(
                        null,
                        this.skrythe.getX(),
                        this.skrythe.getY(),
                        this.skrythe.getZ(),
                        (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(),
                        this.skrythe.getSoundSource(),
                        2.0F,
                        1.0F
                     );
                  this.skrythe.spawnGroundEffects(Vec3.ZERO, 7.0F, 40, 60, 10);
               }
            } else {
               Vec3 retreatVectorxxx = this.skrythe.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).scale(-0.05F);
               if (this.tickCount < 10) {
                  this.skrythe.setDeltaMovement(retreatVectorxxx.add(retreatVectorxxx));
               }
            }
            break;
         case RIGHT:
            if (!this.skrythe.isAerial()) {
               Vec3 retreatVector = this.skrythe.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).scale(0.25);
               if (this.tickCount < 10) {
                  this.skrythe.setDeltaMovement(retreatVector.add(retreatVector));
               }

               if (this.tickCount == 12) {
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
            } else {
               Vec3 retreatVectorx = this.skrythe.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).scale(0.05F);
               if (this.tickCount < 10) {
                  this.skrythe.setDeltaMovement(retreatVectorx.add(retreatVectorx));
               }
            }
      }

      if (this.tickCount > 50 && !this.skrythe.isAerial()) {
         this.isExecuting = false;
      }

      if (this.tickCount > 15 && this.skrythe.isAerial()) {
         this.isExecuting = false;
      }
   }

   private static enum Phase {
      RIGHT,
      LEFT;
   }
}
