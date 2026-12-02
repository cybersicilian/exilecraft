package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class IgnathosRoarGoal extends Goal {
   private IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private float targetYaw;

   public IgnathosRoarGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.ROAR;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.ROAR;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.ignathos.startTrackingEntity(this.ignathos.getTarget(), 20, 5.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.ROAR) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setTurnState(IgnathosEntity.TurnState.NONE.ordinal());
      this.ignathos.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 14) {
         this.ignathos
            .level()
            .playSound(
               null,
               this.ignathos.getX(),
               this.ignathos.getY(),
               this.ignathos.getZ(),
               (SoundEvent)ModSounds.IGNATHOS_ROAR.get(),
               this.ignathos.getSoundSource(),
               5.0F,
               1.0F
            );
      }

      if (this.tickCount == 16) {
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(60, 1.0F, ShakeEasing.EASE_OUT_QUAD), this.ignathos);
         this.ignathos.inflictRoar(30.0, 40);
      }

      if (this.tickCount > 16 && this.tickCount <= 28) {
         ModNetwork.sendToClientsTracking(new GenericParticlePacket(ParticleTypes.FLASH, this.ignathos.head.position(), Vec3.ZERO, true), this.ignathos);
      }

      if (this.tickCount == 38) {
         this.isExecuting = false;
      }
   }
}
