package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class LeivekilthBellyFlopGoal extends Goal {
   private final LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private LeivekilthBellyFlopGoal.Phase phase = LeivekilthBellyFlopGoal.Phase.START;
   private Vec3 slamDirection = Vec3.ZERO;
   private float targetYaw = 0.0F;
   private int phaseTickCount = 0;
   private int leapCount = 0;
   private int maxLeaps = 1;
   private boolean useMegaFinish = false;

   public LeivekilthBellyFlopGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.BELLY_FLOP;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.BELLY_FLOP;
   }

   public void start() {
      this.tickCount = 0;
      this.phaseTickCount = 0;
      this.leapCount = 0;
      this.isExecuting = true;
      this.phase = LeivekilthBellyFlopGoal.Phase.START;
      float hpPct = this.leivekilth.getHealth() / this.leivekilth.getMaxHealth();
      if (hpPct > 0.8F) {
         this.maxLeaps = 0;
         this.useMegaFinish = false;
      } else if (hpPct > 0.5F) {
         this.maxLeaps = 1;
         this.useMegaFinish = false;
      } else if (hpPct > 0.25F) {
         this.maxLeaps = 2;
         this.useMegaFinish = false;
      } else {
         this.maxLeaps = 2;
         this.useMegaFinish = true;
      }

      this.leivekilth.getNavigation().stop();
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.leivekilth.setRotationManual(true);
      this.leivekilth.setBellyFlopState(LeivekilthEntity.BellyFlopState.START.ordinal());
      if (this.leivekilth.getTarget() != null) {
         this.targetYaw = this.leivekilth.getPredictedAngle(5, this.leivekilth.getTarget());
         this.leivekilth.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.leivekilth.setNoGravity(false);
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.BELLY_FLOP) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.leivekilth.setBellyFlopState(LeivekilthEntity.BellyFlopState.NONE.ordinal());
      this.leivekilth.clearActiveDamageParts();
      this.leivekilth.clearHitEntities();
   }

   public void tick() {
      this.tickCount++;
      this.phaseTickCount++;
      switch (this.phase) {
         case START:
            this.tickStart();
            break;
         case TURN:
            this.tickTurn();
            break;
         case SECOND:
            this.tickSecond();
            break;
         case END:
            this.tickEnd();
            break;
         case MEGA_TURN:
            this.tickMegaTurn();
            break;
         case MEGA_LEAP:
            this.tickMegaLeap();
            break;
         case MEGA_CRASH:
            this.tickMegaCrash();
      }
   }

   private void tickStart() {
      if (this.phaseTickCount == 1) {
         this.leivekilth.startTrackingEntity(this.leivekilth.getTarget(), 30, 2.0F);
         this.leivekilth
            .level()
            .playSound(
               null,
               this.leivekilth.getX(),
               this.leivekilth.getY(),
               this.leivekilth.getZ(),
               (SoundEvent)ModSounds.LEIVEKILTH_BELLY_FLOP.get(),
               this.leivekilth.getSoundSource(),
               3.0F,
               1.0F
            );
      }

      if (this.phaseTickCount >= 1 && this.phaseTickCount <= 10) {
         double radians = Math.toRadians((double)this.targetYaw);
         Vec3 backward = new Vec3(-Math.sin(radians), 0.0, Math.cos(radians)).normalize().scale(-0.2);
         this.leivekilth.setDeltaMovement(backward);
      }

      if (this.phaseTickCount == 13) {
         this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale(2.0).add(0.0, 0.8F, 0.0));
      }

      if (this.phaseTickCount > 14 && this.phaseTickCount < 20) {
         this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale((double)this.distanceScaledSpeed(1.2F)).add(0.0, 0.7F, 0.0));
      }

      if (this.phaseTickCount > 20 && this.phaseTickCount < 30) {
         this.leivekilth
            .setDeltaMovement(
               this.leivekilth
                  .getLookAngle()
                  .normalize()
                  .scale((double)this.distanceScaledSpeed(1.2F))
                  .add(0.0, this.leivekilth.getDeltaMovement().y - 0.1F, 0.0)
            );
      }

      if (this.phaseTickCount == 30) {
         this.performSlam();
         this.slamDirection = this.leivekilth.getLookAngle().normalize();
         if (this.maxLeaps == 0) {
            this.transitionTo(LeivekilthBellyFlopGoal.Phase.END, LeivekilthEntity.BellyFlopState.END);
         } else {
            this.transitionTo(LeivekilthBellyFlopGoal.Phase.TURN, LeivekilthEntity.BellyFlopState.TURN);
         }
      }
   }

   private void tickTurn() {
      if (this.phaseTickCount == 1) {
         AbstractLargeMonster.RelativePosition rel = this.leivekilth.getTargetRelativePosition(this.leivekilth.getTarget());
         boolean targetBehind = rel == AbstractLargeMonster.RelativePosition.BACK
            || rel == AbstractLargeMonster.RelativePosition.BACK_LEFT
            || rel == AbstractLargeMonster.RelativePosition.BACK_RIGHT;
         float newYaw = targetBehind ? this.leivekilth.getPredictedAngle(1, this.leivekilth.getTarget()) : this.leivekilth.yBodyRot + 180.0F;
         this.leivekilth.setTargetRotation(newYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.LEFT, true);
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 0.3F)
            .breakShield(200)
            .stun(30)
            .build();
         this.leivekilth.setActivePartAttack(attackDefinition);
         this.leivekilth.activateTailParts();
      }

      float speed = 0.8F * (1.0F - (float)this.phaseTickCount / 11.0F);
      this.leivekilth.setDeltaMovement(this.slamDirection.scale((double)Math.max(speed, 0.0F)));
      if (this.phaseTickCount >= 10) {
         this.leivekilth.clearActiveDamageParts();
         this.leivekilth.clearHitEntities();
         this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale(2.0).add(0.0, 0.8F, 0.0));
         this.transitionTo(LeivekilthBellyFlopGoal.Phase.SECOND, LeivekilthEntity.BellyFlopState.SECOND);
      }
   }

   private void tickSecond() {
      if (this.phaseTickCount == 1) {
         this.leivekilth.startTrackingEntity(this.leivekilth.getTarget(), 30, 2.0F);
         this.leivekilth
            .level()
            .playSound(
               null,
               this.leivekilth.getX(),
               this.leivekilth.getY(),
               this.leivekilth.getZ(),
               (SoundEvent)ModSounds.LEIVEKILTH_BELLY_FLOP_FAST.get(),
               this.leivekilth.getSoundSource(),
               3.0F,
               1.0F
            );
      }

      if (this.phaseTickCount > 1 && this.phaseTickCount < 7) {
         this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale((double)this.distanceScaledSpeed(1.2F)).add(0.0, 0.7F, 0.0));
      }

      if (this.phaseTickCount > 7 && this.phaseTickCount < 18) {
         this.leivekilth
            .setDeltaMovement(
               this.leivekilth
                  .getLookAngle()
                  .normalize()
                  .scale((double)this.distanceScaledSpeed(1.2F))
                  .add(0.0, this.leivekilth.getDeltaMovement().y - 0.1F, 0.0)
            );
      }

      if (this.phaseTickCount == 18) {
         this.performSlam();
         this.leapCount++;
         if (this.leapCount < this.maxLeaps) {
            this.slamDirection = this.leivekilth.getLookAngle().normalize();
            this.transitionTo(LeivekilthBellyFlopGoal.Phase.TURN, LeivekilthEntity.BellyFlopState.TURN);
         } else if (this.useMegaFinish) {
            this.slamDirection = this.leivekilth.getLookAngle().normalize();
            this.transitionTo(LeivekilthBellyFlopGoal.Phase.MEGA_TURN, LeivekilthEntity.BellyFlopState.MEGA_TURN);
         } else {
            this.transitionTo(LeivekilthBellyFlopGoal.Phase.END, LeivekilthEntity.BellyFlopState.END);
         }
      }
   }

   private void tickEnd() {
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.phaseTickCount >= 10) {
         this.isExecuting = false;
      }
   }

   private void tickMegaTurn() {
      if (this.phaseTickCount == 1) {
         AbstractLargeMonster.RelativePosition rel = this.leivekilth.getTargetRelativePosition(this.leivekilth.getTarget());
         boolean targetBehind = rel == AbstractLargeMonster.RelativePosition.BACK
            || rel == AbstractLargeMonster.RelativePosition.BACK_LEFT
            || rel == AbstractLargeMonster.RelativePosition.BACK_RIGHT;
         float newYaw = targetBehind ? this.leivekilth.getPredictedAngle(1, this.leivekilth.getTarget()) : this.leivekilth.yBodyRot + 180.0F;
         this.leivekilth.setTargetRotation(newYaw, 0.0F, 30, AbstractLargeMonster.TurnDirection.LEFT, true);
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 0.3F)
            .breakShield(200)
            .stun(30)
            .build();
         this.leivekilth.setActivePartAttack(attackDefinition);
         this.leivekilth.activateTailParts();
         this.leivekilth
            .level()
            .playSound(
               null,
               this.leivekilth.getX(),
               this.leivekilth.getY(),
               this.leivekilth.getZ(),
               (SoundEvent)ModSounds.GENERIC_DRAG.get(),
               this.leivekilth.getSoundSource(),
               1.0F,
               0.8F
            );
      }

      AttackDefinition attackDefinition = new AttackDefinition.Builder()
         .damage(2.0F)
         .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 0.3F)
         .breakShield(200)
         .stun(30)
         .build();
      this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 0.0), 15.0, 15.0, 15.0, attackDefinition);
      float speed = 1.2F * (1.0F - (float)this.phaseTickCount / 15.0F);
      this.leivekilth.setDeltaMovement(this.slamDirection.scale((double)Math.max(speed, 0.0F)));
      if (this.phaseTickCount >= 15) {
         this.leivekilth.clearActiveDamageParts();
         this.leivekilth.clearHitEntities();
         this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale(0.6F).add(0.0, 3.0, 0.0));
         this.transitionTo(LeivekilthBellyFlopGoal.Phase.MEGA_LEAP, LeivekilthEntity.BellyFlopState.MEGA_LEAP);
      }
   }

   private void tickMegaLeap() {
      if (this.phaseTickCount == 1) {
         this.leivekilth.startTrackingEntity(this.leivekilth.getTarget(), 30, 2.0F);
         this.leivekilth
            .level()
            .playSound(
               null,
               this.leivekilth.getX(),
               this.leivekilth.getY(),
               this.leivekilth.getZ(),
               (SoundEvent)ModSounds.LEIVEKILTH_BELLY_FLOP_FAST.get(),
               this.leivekilth.getSoundSource(),
               3.0F,
               1.0F
            );
      }

      if (this.phaseTickCount > 1 && this.phaseTickCount < 7) {
         this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale((double)this.distanceScaledSpeed(0.3F)).add(0.0, 1.3F, 0.0));
      }

      if (this.phaseTickCount > 7 && this.phaseTickCount < 18) {
         this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale((double)this.distanceScaledSpeed(0.25F)).add(0.0, 0.1F, 0.0));
         this.leivekilth.spawnBombardmentGlobs();
      }

      if (this.phaseTickCount > 18 && this.phaseTickCount < 30) {
         this.leivekilth.setDeltaMovement(this.leivekilth.getLookAngle().normalize().scale((double)this.distanceScaledSpeed(0.3F)).add(0.0, -0.1F, 0.0));
         this.leivekilth.spawnBombardmentGlobs();
      }

      if (this.phaseTickCount > 30 && this.phaseTickCount < 40) {
         this.leivekilth
            .setDeltaMovement(
               this.leivekilth
                  .getLookAngle()
                  .normalize()
                  .scale((double)this.distanceScaledSpeed(0.05F))
                  .add(0.0, this.leivekilth.getDeltaMovement().y - 0.1, 0.0)
            );
      }

      if (this.phaseTickCount == 40) {
         this.performMegaSlam();
         this.transitionTo(LeivekilthBellyFlopGoal.Phase.MEGA_CRASH, LeivekilthEntity.BellyFlopState.MEGA_CRASH);
      }
   }

   private void tickMegaCrash() {
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.phaseTickCount >= 48) {
         this.isExecuting = false;
      }
   }

   private float distanceScaledSpeed(float maxSpeed) {
      float minSpeed = 0.3F;
      float nearDist = 5.0F;
      float farDist = 20.0F;
      if (this.leivekilth.getTarget() == null) {
         return maxSpeed;
      } else {
         double dx = this.leivekilth.getTarget().getX() - this.leivekilth.getX();
         double dz = this.leivekilth.getTarget().getZ() - this.leivekilth.getZ();
         float dist = (float)Math.sqrt(dx * dx + dz * dz);
         float t = (dist - 5.0F) / 15.0F;
         t = Math.max(0.0F, Math.min(1.0F, t));
         return 0.3F + t * (maxSpeed - 0.3F);
      }
   }

   private void performSlam() {
      this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, 0.0), 8.0F, 100, 20, 10);
      this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 0.0), 4.0F, 240);
      this.leivekilth
         .level()
         .playSound(
            null,
            this.leivekilth.getX(),
            this.leivekilth.getY(),
            this.leivekilth.getZ(),
            (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
            this.leivekilth.getSoundSource(),
            3.0F,
            0.85F
         );
      ModNetwork.sendToClientsTracking(new ScreenShakePacket(80, 1.0F, ShakeEasing.IMPACT), this.leivekilth);
      AttackDefinition attackDefinition = new AttackDefinition.Builder()
         .damage(3.0F)
         .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.3F)
         .breakShield(200)
         .stun(60)
         .build();
      this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 0.0), 15.0, 15.0, 15.0, attackDefinition);
   }

   private void performMegaSlam() {
      this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, 0.0), 16.0F, 300, 100, 30);
      this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 0.0), 4.0F, 240);
      this.leivekilth
         .level()
         .playSound(
            null,
            this.leivekilth.getX(),
            this.leivekilth.getY(),
            this.leivekilth.getZ(),
            (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
            this.leivekilth.getSoundSource(),
            3.0F,
            0.85F
         );
      ModNetwork.sendToClientsTracking(new ScreenShakePacket(160, 4.0F, ShakeEasing.IMPACT), this.leivekilth);
      AttackDefinition attackDefinition = new AttackDefinition.Builder()
         .damage(4.0F)
         .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 2.0)
         .ignoreShield()
         .stun(80)
         .build();
      this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 0.0), 30.0, 30.0, 30.0, attackDefinition);
   }

   private void transitionTo(LeivekilthBellyFlopGoal.Phase nextPhase, LeivekilthEntity.BellyFlopState nextState) {
      this.phase = nextPhase;
      this.phaseTickCount = 0;
      this.leivekilth.setBellyFlopState(nextState.ordinal());
   }

   private static enum Phase {
      START,
      TURN,
      SECOND,
      END,
      MEGA_TURN,
      MEGA_LEAP,
      MEGA_CRASH;
   }
}
