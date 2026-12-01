package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class SkrytheRoarGoal extends Goal {
   private final SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isAbilityEnraged = false;
   private SkrytheRoarGoal.Phase currentPhase;
   private float targetYaw;
   private boolean isExecuting = false;

   public SkrytheRoarGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.ROAR && this.skrythe.getTarget() != null;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.ROAR;
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.ROAR) {
         this.skrythe.setRotationManual(false);
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.skrythe.setRoarState(SkrytheEntity.RoarState.NONE.ordinal());
      this.currentPhase = null;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.isAbilityEnraged = this.skrythe.isAbilityEnraged();
      this.skrythe.getNavigation().stop();
      this.skrythe.setRotationManual(true);
      this.targetYaw = this.skrythe.getPredictedAngle(5, this.skrythe.getTarget());
      Vec3 vecToTarget = this.skrythe.getPredictedTargetPosition(this.skrythe.getTarget(), 5).subtract(this.skrythe.position()).normalize();
      double dotProduct = vecToTarget.dot(this.skrythe.getLookAngle());
      if (dotProduct > 0.8) {
         this.currentPhase = SkrytheRoarGoal.Phase.FRONT;
         this.skrythe.setRoarState(SkrytheEntity.RoarState.FRONT.ordinal());
      } else if (this.skrythe.isPositionOnLeft(this.skrythe.getPredictedTargetPosition(this.skrythe.getTarget(), 5))) {
         this.skrythe.setRoarState(SkrytheEntity.RoarState.LEFT.ordinal());
         this.currentPhase = SkrytheRoarGoal.Phase.LEFT;
      } else {
         this.skrythe.setRoarState(SkrytheEntity.RoarState.RIGHT.ordinal());
         this.currentPhase = SkrytheRoarGoal.Phase.RIGHT;
      }
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case LEFT:
            if (this.tickCount == 5) {
               this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 15, AbstractLargeMonster.TurnDirection.LEFT, true);
            }

            if (this.tickCount == 16) {
               ModNetwork.sendToClientsTracking(new ScreenShakePacket(80, 1.0F, ShakeEasing.EASE_OUT_QUAD), this.skrythe);
               this.skrythe.inflictRoar(30.0, 40);
               this.skrythe
                  .level()
                  .playSound(
                     null,
                     this.skrythe.getX(),
                     this.skrythe.getY(),
                     this.skrythe.getZ(),
                     (SoundEvent)ModSounds.SKRYTHE_ROAR.get(),
                     this.skrythe.getSoundSource(),
                     5.0F,
                     1.0F
                  );
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(2.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.NONE, 1.0)
                  .breakShield(200)
                  .stun(45)
                  .build();
               this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 12.0), 8.0, 30.0, 20.0, attackDefinition);
            }

            if (this.tickCount > 16 && this.tickCount <= 27) {
               ModNetwork.sendToClientsTracking(
                  new GenericParticlePacket(ParticleTypes.FLASH, this.skrythe.getHeadPart().position(), Vec3.ZERO, true), this.skrythe
               );
            }

            if (this.tickCount > 40) {
               this.isExecuting = false;
            }
            break;
         case RIGHT:
            if (this.tickCount == 5) {
               this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 15, AbstractLargeMonster.TurnDirection.RIGHT, true);
            }

            if (this.tickCount == 16) {
               ModNetwork.sendToClientsTracking(new ScreenShakePacket(80, 1.0F, ShakeEasing.EASE_OUT_QUAD), this.skrythe);
               this.skrythe.inflictRoar(30.0, 40);
               this.skrythe
                  .level()
                  .playSound(
                     null,
                     this.skrythe.getX(),
                     this.skrythe.getY(),
                     this.skrythe.getZ(),
                     (SoundEvent)ModSounds.SKRYTHE_ROAR.get(),
                     this.skrythe.getSoundSource(),
                     5.0F,
                     1.0F
                  );
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(2.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.NONE, 1.0)
                  .breakShield(200)
                  .stun(45)
                  .build();
               this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 12.0), 8.0, 30.0, 20.0, attackDefinition);
            }

            if (this.tickCount > 16 && this.tickCount <= 27) {
               ModNetwork.sendToClientsTracking(
                  new GenericParticlePacket(ParticleTypes.FLASH, this.skrythe.getHeadPart().position(), Vec3.ZERO, true), this.skrythe
               );
            }

            if (this.tickCount > 40) {
               this.isExecuting = false;
            }
            break;
         case FRONT:
            if (this.tickCount == 10) {
               ModNetwork.sendToClientsTracking(new ScreenShakePacket(80, 1.0F, ShakeEasing.EASE_OUT_QUAD), this.skrythe);
               this.skrythe.inflictRoar(30.0, 40);
               this.skrythe
                  .level()
                  .playSound(
                     null,
                     this.skrythe.getX(),
                     this.skrythe.getY(),
                     this.skrythe.getZ(),
                     (SoundEvent)ModSounds.SKRYTHE_ROAR.get(),
                     this.skrythe.getSoundSource(),
                     5.0F,
                     1.0F
                  );
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(2.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.NONE, 1.0)
                  .breakShield(200)
                  .stun(45)
                  .build();
               this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 12.0), 8.0, 30.0, 20.0, attackDefinition);
            }

            if (this.tickCount > 10 && this.tickCount <= 23) {
               ModNetwork.sendToClientsTracking(
                  new GenericParticlePacket(ParticleTypes.FLASH, this.skrythe.getHeadPart().position(), Vec3.ZERO, true), this.skrythe
               );
            }

            if (this.tickCount > 30) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      RIGHT,
      LEFT,
      FRONT;
   }
}
