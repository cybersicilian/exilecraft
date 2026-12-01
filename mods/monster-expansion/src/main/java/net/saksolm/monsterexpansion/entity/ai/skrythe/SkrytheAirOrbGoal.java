package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class SkrytheAirOrbGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isAbilityEnraged = false;
   private boolean isExecuting = false;

   public SkrytheAirOrbGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_ORB;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_ORB;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.isAbilityEnraged = this.skrythe.isAbilityEnraged();
      if (!this.isAbilityEnraged) {
         this.skrythe
            .level()
            .playSound(
               null,
               this.skrythe.getX(),
               this.skrythe.getY(),
               this.skrythe.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_AIR_ORB.get(),
               this.skrythe.getSoundSource(),
               3.0F,
               1.0F
            );
      } else {
         this.skrythe
            .level()
            .playSound(
               null,
               this.skrythe.getX(),
               this.skrythe.getY(),
               this.skrythe.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_ENRAGED_AIR_ORB.get(),
               this.skrythe.getSoundSource(),
               3.0F,
               1.0F
            );
      }

      this.skrythe.setRotationManual(true);
      this.skrythe.resetPartOffsets();
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_ORB) {
         this.skrythe.setRotationManual(false);
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.skrythe.getTarget() != null) {
         float targetYaw = this.skrythe.getPredictedAngle(20);
         this.skrythe.setTargetRotation(targetYaw, 0.0F, 20);
      }

      if (!this.isAbilityEnraged) {
         if (this.tickCount == 15) {
            Vec3 spawnPos = this.skrythe.getEyePosition().add(this.skrythe.getLookAngle().scale(7.0));
            Vec3 direction = this.skrythe.getPredictedDirection(spawnPos, 20);
            Vec3 movementVector = direction.scale(1.2);
            float targetYaw = this.skrythe.getYawFromDirection(direction);
            this.skrythe.setTargetRotation(targetYaw, 0.0F, 20);
            this.skrythe.fireDistortionOrb(spawnPos, movementVector);
         }

         if (this.tickCount == 20) {
            this.isExecuting = false;
         }
      } else {
         if (this.tickCount == 15) {
            this.skrythe.resetPartOffsets();
            Vec3 spawnPos = this.skrythe.getEyePosition().add(this.skrythe.getLookAngle().scale(7.0));
            Vec3 direction = this.skrythe.getPredictedDirection(spawnPos, 20);
            Vec3 movementVector = direction.scale(1.2);
            float targetYaw = this.skrythe.getYawFromDirection(direction);
            this.skrythe.setTargetRotation(targetYaw, 0.0F, 20);
            this.skrythe.fireDistortionOrb(spawnPos, movementVector);
         }

         if (this.tickCount == 20) {
            Vec3 spawnPos = this.skrythe.getEyePosition().add(this.skrythe.getLookAngle().scale(7.0));
            Vec3 direction = this.skrythe.getPredictedDirection(spawnPos, 20);
            Vec3 movementVector = direction.scale(1.2);
            float targetYaw = this.skrythe.getYawFromDirection(direction);
            this.skrythe.setTargetRotation(targetYaw, 0.0F, 20);
            this.skrythe.fireDistortionOrb(spawnPos, movementVector);
         }

         if (this.tickCount == 23) {
            Vec3 spawnPos = this.skrythe.getEyePosition().add(this.skrythe.getLookAngle().scale(7.0));
            Vec3 direction = this.skrythe.getPredictedDirection(spawnPos, 20);
            Vec3 movementVector = direction.scale(1.2);
            float targetYaw = this.skrythe.getYawFromDirection(direction);
            this.skrythe.setTargetRotation(targetYaw, 0.0F, 20);
            this.skrythe.fireDistortionOrb(spawnPos, movementVector);
         }

         if (this.tickCount == 28) {
            Vec3 spawnPos = this.skrythe.getEyePosition().add(this.skrythe.getLookAngle().scale(7.0));
            Vec3 direction = this.skrythe.getPredictedDirection(spawnPos, 20);
            Vec3 movementVector = direction.scale(1.2);
            float targetYaw = this.skrythe.getYawFromDirection(direction);
            this.skrythe.setTargetRotation(targetYaw, 0.0F, 20);
            this.skrythe.fireDistortionOrb(spawnPos, movementVector);
         }

         if (this.tickCount == 38) {
            this.isExecuting = false;
         }
      }
   }
}
