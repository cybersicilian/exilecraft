package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class LeivekilthTailCutGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private LeivekilthTailCutGoal.Phase currentPhase;

   public LeivekilthTailCutGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.TAIL_CUT;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.TAIL_CUT;
   }

   public void start() {
      this.tickCount = 0;
      this.leivekilth.stopTracking();
      this.leivekilth.setBlowHoleActive(false);
      this.isExecuting = true;
      this.leivekilth.getNavigation().stop();
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.leivekilth.setRotationManual(true);
      this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.STAGGER);
      if (this.leivekilth.isAerial()) {
         this.currentPhase = LeivekilthTailCutGoal.Phase.START;
         this.leivekilth.setAirTailCutState(LeivekilthEntity.AirTailCutState.START.ordinal());
      } else {
         this.currentPhase = null;
      }

      this.leivekilth
         .level()
         .playSound(
            null,
            this.leivekilth.getX(),
            this.leivekilth.getY(),
            this.leivekilth.getZ(),
            (SoundEvent)ModSounds.LEIVEKILTH_TAIL_CUT.get(),
            this.leivekilth.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.TAIL_CUT) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setCurrentStaggerState(LeivekilthEntity.StaggerState.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.leivekilth.setAirTailCutState(LeivekilthEntity.AirTailCutState.NONE.ordinal());
      this.currentPhase = null;
      this.leivekilth.disableFly();
   }

   public void tick() {
      this.tickCount++;
      if (this.currentPhase == null) {
         if (this.tickCount < 15) {
            this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale(0.5));
         }

         if (this.tickCount == 20) {
            this.leivekilth.setTargetRotation(this.leivekilth.yBodyRot + 180.0F, 0.0F, 30, AbstractLargeMonster.TurnDirection.RIGHT, true);
         }

         if (this.tickCount == 40) {
            this.isExecuting = false;
         }
      } else {
         switch (this.currentPhase) {
            case START:
               if (this.tickCount > 7) {
                  this.leivekilth.setDeltaMovement(this.leivekilth.getDeltaMovement().add(new Vec3(0.0, -0.1, 0.0)));
               }

               if (this.tickCount > 10) {
                  this.currentPhase = LeivekilthTailCutGoal.Phase.FALL;
                  this.leivekilth.setAirTailCutState(LeivekilthEntity.AirTailCutState.FALL.ordinal());
                  this.tickCount = 0;
               }
               break;
            case FALL:
               this.leivekilth.setDeltaMovement(this.leivekilth.getDeltaMovement().add(new Vec3(0.0, -0.2, 0.0)));
               this.leivekilth.setDeltaMovement(new Vec3(0.0, -2.0, 0.0));
               BlockPos posBelow = this.leivekilth.blockPosition().below(1);
               if (!this.leivekilth.level().getBlockState(posBelow).isAir()) {
                  this.currentPhase = LeivekilthTailCutGoal.Phase.CRASH;
                  this.leivekilth.setAirTailCutState(LeivekilthEntity.AirTailCutState.CRASH.ordinal());
                  this.tickCount = 0;
               }
               break;
            case CRASH:
               if (this.tickCount == 1) {
                  this.leivekilth
                     .level()
                     .playSound(
                        null,
                        this.leivekilth.getX(),
                        this.leivekilth.getY(),
                        this.leivekilth.getZ(),
                        (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
                        this.leivekilth.getSoundSource(),
                        2.0F,
                        1.0F
                     );
                  this.leivekilth.spawnGroundEffects(Vec3.ZERO, 5.0F, 5, 5, 1);
               }

               if (this.tickCount > 30) {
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
