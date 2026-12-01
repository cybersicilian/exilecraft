package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class LeivekilthToppleGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private LeivekilthToppleGoal.Phase currentPhase;

   public LeivekilthToppleGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.TOPPLE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.TOPPLE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.stopTracking();
      this.leivekilth.getNavigation().stop();
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.leivekilth.setRotationManual(true);
      this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.STAGGER);
      if (this.leivekilth.isAerial()) {
         this.currentPhase = LeivekilthToppleGoal.Phase.START;
         this.leivekilth.setAirToppleState(LeivekilthEntity.AirToppleState.START.ordinal());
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
            (SoundEvent)ModSounds.LEIVEKILTH_STAGGER.get(),
            this.leivekilth.getSoundSource(),
            2.0F,
            1.0F
         );
      this.leivekilth.setBlowHoleActive(false);
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentStaggerState() == LeivekilthEntity.StaggerState.TOPPLE) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setCurrentStaggerState(LeivekilthEntity.StaggerState.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.leivekilth.setAirToppleState(LeivekilthEntity.AirToppleState.NONE.ordinal());
      this.leivekilth.disableFly();
      this.currentPhase = null;
   }

   public void tick() {
      this.tickCount++;
      if (this.currentPhase == null) {
         if (this.tickCount < 5) {
            this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale(-0.35F));
         }

         if (this.tickCount > 15 && this.tickCount < 20) {
            this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale(0.35F));
         }

         if (this.tickCount == 19) {
            this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, 4.0), 4.0F, 10, 10, 5);
            this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 4.0), 4.0F, 240);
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
         }

         if (this.tickCount > 112) {
            this.isExecuting = false;
         }
      } else {
         switch (this.currentPhase) {
            case START:
               if (this.tickCount > 7) {
                  this.leivekilth.setDeltaMovement(this.leivekilth.getDeltaMovement().add(new Vec3(0.0, -0.2, 0.0)));
               }

               if (this.tickCount > 13) {
                  this.currentPhase = LeivekilthToppleGoal.Phase.FALL;
                  this.leivekilth.setAirToppleState(LeivekilthEntity.AirToppleState.FALL.ordinal());
                  this.tickCount = 0;
               }
               break;
            case FALL:
               this.leivekilth.setDeltaMovement(this.leivekilth.getDeltaMovement().add(new Vec3(0.0, -0.2, 0.0)));
               this.leivekilth.setDeltaMovement(new Vec3(0.0, -2.0, 0.0));
               BlockPos posBelow = this.leivekilth.blockPosition().below(1);
               if (!this.leivekilth.level().getBlockState(posBelow).isAir()) {
                  this.currentPhase = LeivekilthToppleGoal.Phase.CRASH;
                  this.leivekilth.setAirToppleState(LeivekilthEntity.AirToppleState.CRASH.ordinal());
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

               if (this.tickCount > 101) {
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
