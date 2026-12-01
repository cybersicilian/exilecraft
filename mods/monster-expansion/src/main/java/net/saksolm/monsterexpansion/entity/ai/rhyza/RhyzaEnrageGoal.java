package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class RhyzaEnrageGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RhyzaEnrageGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.wantsToEnrage() && this.rhyza.getCurrentStaggerState() == RhyzaEntity.StaggerState.NONE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.ENRAGE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.setEnraged(true);
      this.rhyza.setCurrentAbility(RhyzaEntity.Ability.ENRAGE);
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
      this.rhyza.startTrackingEntity(this.rhyza.getTarget(), 20, 5.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.ENRAGE) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
      }

      this.rhyza.setWantsToEnrage(false);
      this.rhyza.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 16) {
         this.rhyza
            .level()
            .playSound(
               null,
               this.rhyza.getX(),
               this.rhyza.getY(),
               this.rhyza.getZ(),
               (SoundEvent)ModSounds.RHYZA_ROAR_ENRAGE.get(),
               this.rhyza.getSoundSource(),
               5.0F,
               1.0F
            );
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(60, 1.0F, ShakeEasing.EASE_OUT_QUAD), this.rhyza);
         this.rhyza.inflictRoar(30.0, 40);
      }

      if (this.tickCount > 1 && this.tickCount <= 10) {
         Vec3 retreatVector = this.rhyza.getLookAngle().scale(0.15);
         this.rhyza.setDeltaMovement(retreatVector);
      }

      if (this.tickCount > 16 && this.tickCount <= 25) {
         ModNetwork.sendToClientsTracking(
            new GenericParticlePacket(ParticleTypes.FLASH, this.rhyza.getHeadPart().position(), Vec3.ZERO, true), this.rhyza
         );
      }

      if (this.tickCount > 45) {
         this.isExecuting = false;
      }
   }
}
