package net.saksolm.monsterexpansion.entity.ai.skrythe;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class SkrytheTailCutGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount;
   private Vec3 retreatVector;
   private boolean isExecuting = false;
   private SkrytheTailCutGoal.AirPhase currentPhase;

   public SkrytheTailCutGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
   }

   public boolean canUse() {
      return this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.TAIL_CUT;
   }

   public boolean canContinueToUse() {
      return this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.TAIL_CUT && this.isExecuting;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.setCurrentAbility(SkrytheEntity.Ability.STAGGER);
      this.skrythe.getNavigation().stop();
      this.skrythe.setDeltaMovement(Vec3.ZERO);
      this.skrythe.setRotationManual(true);
      if (this.skrythe.isAerial()) {
         this.currentPhase = SkrytheTailCutGoal.AirPhase.START;
         this.skrythe.setAirTailCutState(SkrytheEntity.AirTailCutState.START.ordinal());
      }

      this.skrythe
         .level()
         .playSound(
            null,
            this.skrythe.getX(),
            this.skrythe.getY(),
            this.skrythe.getZ(),
            (SoundEvent)ModSounds.SKRYTHE_TAIL_CUT.get(),
            this.skrythe.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.TAIL_CUT) {
         this.skrythe.setRotationManual(false);
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      if (this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.TAIL_CUT) {
         this.skrythe.setCurrentStaggerState(SkrytheEntity.StaggerState.NONE);
      }

      this.skrythe.setAirTailCutState(SkrytheEntity.AirTailCutState.NONE.ordinal());
      this.currentPhase = null;
   }

   public void tick() {
      this.tickCount++;
      if (this.currentPhase == null) {
         if (this.tickCount == 1) {
            this.retreatVector = this.skrythe.getLookAngle().scale(0.7F);
         }

         if (this.tickCount < 10) {
            this.skrythe.setDeltaMovement(this.retreatVector.x, this.skrythe.getDeltaMovement().y, this.retreatVector.z);
         }

         if (this.tickCount >= 10 && this.tickCount < 20) {
            double FRICTION = 0.95;
            this.skrythe.setDeltaMovement(this.retreatVector);
            this.retreatVector = this.retreatVector.scale(0.95);
         }

         if (this.tickCount == 10) {
            this.skrythe.setTargetRotation(this.skrythe.yBodyRot - 90.0F, 0.0F, 30, AbstractLargeMonster.TurnDirection.SHORTEST, true);
         }

         if (this.tickCount == 17) {
            this.skrythe.spawnGroundEffects(Vec3.ZERO, 5.0F, 20, 20, 5);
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
         }

         if (this.tickCount == 25) {
            this.skrythe.setTargetRotation(this.skrythe.yBodyRot - 45.0F, 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
         }

         if (this.tickCount == 35) {
            this.skrythe.setTargetRotation(this.skrythe.yBodyRot - 45.0F, 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
         }

         if (this.tickCount == 37) {
            this.skrythe
               .level()
               .playSound(
                  null,
                  this.skrythe.getX(),
                  this.skrythe.getY(),
                  this.skrythe.getZ(),
                  (SoundEvent)ModSounds.SKRYTHE_TAIL_CUT_RECOVER.get(),
                  this.skrythe.getSoundSource(),
                  2.0F,
                  1.0F
               );
         }

         if (this.tickCount > 45) {
            this.isExecuting = false;
         }
      } else {
         switch (this.currentPhase) {
            case START:
               if (this.tickCount > 7) {
                  this.skrythe.setDeltaMovement(this.skrythe.getDeltaMovement().add(new Vec3(0.0, -0.1, 0.0)));
               }

               if (this.tickCount > 10) {
                  this.currentPhase = SkrytheTailCutGoal.AirPhase.FALL;
                  this.skrythe.setAirTailCutState(SkrytheEntity.AirTailCutState.FALL.ordinal());
                  this.tickCount = 0;
               }
               break;
            case FALL:
               this.skrythe.setDeltaMovement(this.skrythe.getDeltaMovement().add(new Vec3(0.0, -0.2, 0.0)));
               this.skrythe.setDeltaMovement(new Vec3(0.0, -2.0, 0.0));
               BlockPos posBelow = this.skrythe.blockPosition().below(1);
               if (!this.skrythe.level().getBlockState(posBelow).isAir()) {
                  this.currentPhase = SkrytheTailCutGoal.AirPhase.CRASH;
                  this.skrythe.setAirTailCutState(SkrytheEntity.AirTailCutState.CRASH.ordinal());
                  this.tickCount = 0;
               }
               break;
            case CRASH:
               if (this.tickCount == 1) {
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
               }

               if (this.tickCount < 10) {
                  this.retreatVector = this.skrythe.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0).scale(0.5));
                  this.skrythe.setDeltaMovement(this.retreatVector.x, this.skrythe.getDeltaMovement().y, this.retreatVector.z);
                  this.skrythe.spawnGroundEffects(Vec3.ZERO, 5.0F, 5, 5, 1);
               }

               if (this.tickCount == 10) {
                  this.skrythe.setTargetRotation(this.skrythe.yBodyRot - 90.0F, 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
               }

               if (this.tickCount == 20) {
                  this.skrythe.setTargetRotation(this.skrythe.yBodyRot - 45.0F, 0.0F, 15, AbstractLargeMonster.TurnDirection.SHORTEST, true);
               }

               if (this.tickCount == 30) {
                  this.skrythe.setTargetRotation(this.skrythe.yBodyRot - 45.0F, 0.0F, 15, AbstractLargeMonster.TurnDirection.SHORTEST, true);
               }

               if (this.tickCount == 33) {
                  this.skrythe
                     .level()
                     .playSound(
                        null,
                        this.skrythe.getX(),
                        this.skrythe.getY(),
                        this.skrythe.getZ(),
                        (SoundEvent)ModSounds.SKRYTHE_TAIL_CUT_RECOVER.get(),
                        this.skrythe.getSoundSource(),
                        2.0F,
                        1.0F
                     );
               }

               if (this.tickCount > 40) {
                  this.isExecuting = false;
                  this.skrythe.disableFly();
               }
         }
      }
   }

   private static enum AirPhase {
      NONE,
      START,
      FALL,
      CRASH;
   }
}
