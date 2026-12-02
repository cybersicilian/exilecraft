package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class IgnathosIgniteGoal extends Goal {
   private IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private float targetYaw;

   public IgnathosIgniteGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.wantsToIgnite();
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.IGNITE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.ignathos.setWantsToIgnite(false);
      this.ignathos.setCurrentAbility(IgnathosEntity.Ability.IGNITE);
      this.ignathos.startTrackingEntity(this.ignathos.getTarget(), 20, 5.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.IGNITE) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setTurnState(IgnathosEntity.TurnState.NONE.ordinal());
      this.ignathos.setRotationManual(false);
      this.ignathos.setHasFuel(true);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 6 || this.tickCount == 15 || this.tickCount == 20 || this.tickCount == 35) {
         this.ignathos
            .level()
            .playSound(
               null, this.ignathos.getX(), this.ignathos.getY(), this.ignathos.getZ(), SoundEvents.FLINTANDSTEEL_USE, this.ignathos.getSoundSource(), 2.0F, 1.0F
            );
         this.spawnFlameParticles();
      }

      if (this.tickCount == 33) {
         this.ignathos
            .level()
            .playSound(
               null,
               this.ignathos.getX(),
               this.ignathos.getY(),
               this.ignathos.getZ(),
               (SoundEvent)ModSounds.IGNATHOS_IGNITE.get(),
               this.ignathos.getSoundSource(),
               5.0F,
               1.0F
            );
      }

      if (this.tickCount == 36) {
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(60, 1.0F, ShakeEasing.EASE_OUT_QUAD), this.ignathos);
         this.ignathos.inflictRoar(30.0, 40);
         this.ignathos.setHasFuel(true);
         this.spawnAggressiveFlameParticles();
      }

      if (this.tickCount > 36 && this.tickCount <= 50) {
         ModNetwork.sendToClientsTracking(new GenericParticlePacket(ParticleTypes.FLASH, this.ignathos.head.position(), Vec3.ZERO, true), this.ignathos);
         this.spawnContinuousFlameParticles();
      }

      if (this.tickCount == 65) {
         this.isExecuting = false;
      }
   }

   private void spawnFlameParticles() {
      Vec3 headPos = this.ignathos.head.position();

      for (int i = 0; i < 16; i++) {
         double velX = (this.ignathos.getRandom().nextDouble() - 0.5) * 0.6;
         double velY = this.ignathos.getRandom().nextDouble() * 0.5 + 0.1;
         double velZ = (this.ignathos.getRandom().nextDouble() - 0.5) * 0.6;
         ModNetwork.sendToClientsTracking(new GenericParticlePacket(ParticleTypes.FLAME, headPos, new Vec3(velX, velY, velZ), true), this.ignathos);
      }
   }

   private void spawnAggressiveFlameParticles() {
      Vec3 headPos = this.ignathos.head.position();

      for (int i = 0; i < 48; i++) {
         double velX = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.8;
         double velY = this.ignathos.getRandom().nextDouble() * 1.2 + 0.3;
         double velZ = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.8;
         ModNetwork.sendToClientsTracking(
            new GenericParticlePacket((ParticleOptions)ModParticles.FLAME_GLOB.get(), headPos, new Vec3(velX, velY, velZ), true), this.ignathos
         );
      }

      for (int i = 0; i < 20; i++) {
         double velX = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.2;
         double velY = this.ignathos.getRandom().nextDouble() * 0.8 + 0.2;
         double velZ = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.2;
         ModNetwork.sendToClientsTracking(new GenericParticlePacket(ParticleTypes.FLAME, headPos, new Vec3(velX, velY, velZ), true), this.ignathos);
      }

      for (int i = 0; i < 20; i++) {
         double velX = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.2;
         double velY = this.ignathos.getRandom().nextDouble() * 0.8 + 0.2;
         double velZ = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.2;
         ModNetwork.sendToClientsTracking(new GenericParticlePacket(ParticleTypes.LARGE_SMOKE, headPos, new Vec3(velX, velY, velZ), true), this.ignathos);
      }
   }

   private void spawnContinuousFlameParticles() {
      Vec3 headPos = this.ignathos.head.position();

      for (int i = 0; i < 5; i++) {
         double velX = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.8;
         double velY = this.ignathos.getRandom().nextDouble() * 1.2 + 0.3;
         double velZ = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.8;
         ModNetwork.sendToClientsTracking(
            new GenericParticlePacket((ParticleOptions)ModParticles.FLAME_GLOB.get(), headPos, new Vec3(velX, velY, velZ), true), this.ignathos
         );
      }

      for (int i = 0; i < 2; i++) {
         double velX = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.2;
         double velY = this.ignathos.getRandom().nextDouble() * 0.8 + 0.2;
         double velZ = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.2;
         ModNetwork.sendToClientsTracking(new GenericParticlePacket(ParticleTypes.FLAME, headPos, new Vec3(velX, velY, velZ), true), this.ignathos);
      }

      for (int i = 0; i < 2; i++) {
         double velX = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.2;
         double velY = this.ignathos.getRandom().nextDouble() * 0.8 + 0.2;
         double velZ = (this.ignathos.getRandom().nextDouble() - 0.5) * 1.2;
         ModNetwork.sendToClientsTracking(new GenericParticlePacket(ParticleTypes.LARGE_SMOKE, headPos, new Vec3(velX, velY, velZ), true), this.ignathos);
      }
   }
}
