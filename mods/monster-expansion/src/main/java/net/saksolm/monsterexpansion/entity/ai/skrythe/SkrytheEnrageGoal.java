package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class SkrytheEnrageGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public SkrytheEnrageGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.wantsToEnrage() && this.skrythe.getCurrentAbility() != SkrytheEntity.Ability.STAGGER;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.ENRAGE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.setCurrentAbility(SkrytheEntity.Ability.ENRAGE);
      this.skrythe.getNavigation().stop();
      this.skrythe.setEnraged(true);
      this.skrythe.resetPartOffsets();
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.ENRAGE) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.skrythe.setWantsToEnrage(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 7 && !this.skrythe.isAerial()) {
         this.skrythe
            .level()
            .playSound(
               null,
               this.skrythe.getX(),
               this.skrythe.getY(),
               this.skrythe.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_ROAR_ENRAGE.get(),
               this.skrythe.getSoundSource(),
               5.0F,
               1.0F
            );
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(120, 2.0F, ShakeEasing.EASE_OUT_QUAD), this.skrythe);
         this.skrythe.inflictRoar(30.0, 70);
      }

      if (this.tickCount == 10 && this.skrythe.isAerial()) {
         this.skrythe
            .level()
            .playSound(
               null,
               this.skrythe.getX(),
               this.skrythe.getY(),
               this.skrythe.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_ROAR_ENRAGE.get(),
               this.skrythe.getSoundSource(),
               5.0F,
               1.0F
            );
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(250, 2.0F), this.skrythe);
         this.skrythe.inflictRoar(30.0, 40);
      }

      if (this.tickCount >= 7 && this.tickCount <= 40 && !this.skrythe.isAerial()) {
         ModNetwork.sendToClientsTracking(
            new GenericParticlePacket(ParticleTypes.FLASH, this.skrythe.getHeadPart().position(), Vec3.ZERO, true), this.skrythe
         );
      }

      if (this.tickCount >= 7 && this.tickCount <= 25 && this.skrythe.isAerial()) {
         ModNetwork.sendToClientsTracking(
            new GenericParticlePacket(ParticleTypes.FLASH, this.skrythe.getHeadPart().position(), Vec3.ZERO, true), this.skrythe
         );
      }

      if (this.tickCount == 33 && this.skrythe.isAerial()) {
         this.isExecuting = false;
      }

      if (this.tickCount == 52 && !this.skrythe.isAerial()) {
         this.isExecuting = false;
      }
   }
}
