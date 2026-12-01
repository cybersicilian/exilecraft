package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class LeivekilthRoarGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public LeivekilthRoarGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.ROAR;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.ROAR;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.getNavigation().stop();
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.leivekilth.setRotationManual(true);
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.ROAR) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.leivekilth.toggleIceBreath(false);
      this.leivekilth.stopTracking();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 1) {
         this.leivekilth.startTrackingEntity(this.leivekilth.getTarget(), 20, 5.0F);
      }

      if (this.tickCount == 11) {
         this.leivekilth
            .level()
            .playSound(
               null,
               this.leivekilth.getX(),
               this.leivekilth.getY(),
               this.leivekilth.getZ(),
               (SoundEvent)ModSounds.LEIVEKILTH_ROAR.get(),
               this.leivekilth.getSoundSource(),
               5.0F,
               1.0F
            );
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(120, 2.0F, ShakeEasing.EASE_OUT_QUAD), this.leivekilth);
         this.leivekilth.inflictRoar(30.0, 80);
      }

      if (this.tickCount >= 11 && this.tickCount <= 50) {
         ModNetwork.sendToClientsTracking(
            new GenericParticlePacket(ParticleTypes.FLASH, this.leivekilth.getHeadPart().position(), Vec3.ZERO, true), this.leivekilth
         );
      }

      if (this.tickCount == 65) {
         this.isExecuting = false;
      }
   }
}
