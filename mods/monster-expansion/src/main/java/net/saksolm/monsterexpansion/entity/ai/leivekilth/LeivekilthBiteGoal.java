package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class LeivekilthBiteGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private LeivekilthBiteGoal.Phase currentPhase = null;
   private float targetYaw = 0.0F;
   private boolean isExecuting = false;

   public LeivekilthBiteGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.BITE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.BITE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.getNavigation().stop();
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.leivekilth.setRotationManual(true);
      this.targetYaw = this.leivekilth.getPredictedAngle(5, this.leivekilth.getTarget());
      Vec3 vecToTarget = this.leivekilth.getPredictedTargetPosition(this.leivekilth.getTarget(), 5).subtract(this.leivekilth.position()).normalize();
      double dotProduct = vecToTarget.dot(this.leivekilth.getLookAngle());
      if (dotProduct > 0.8) {
         this.currentPhase = LeivekilthBiteGoal.Phase.FRONT;
         this.leivekilth.setBiteState(RakothEntity.SlamState.FRONT.ordinal());
      } else if (this.leivekilth.isPositionOnLeft(this.leivekilth.getPredictedTargetPosition(this.leivekilth.getTarget(), 5))) {
         this.leivekilth.setBiteState(RakothEntity.SlamState.LEFT.ordinal());
         this.currentPhase = LeivekilthBiteGoal.Phase.LEFT;
      } else {
         this.leivekilth.setBiteState(RakothEntity.SlamState.RIGHT.ordinal());
         this.currentPhase = LeivekilthBiteGoal.Phase.RIGHT;
      }

      this.leivekilth
         .level()
         .playSound(
            null,
            this.leivekilth.getX(),
            this.leivekilth.getY(),
            this.leivekilth.getZ(),
            (SoundEvent)ModSounds.LEIVEKILTH_GROWL.get(),
            this.leivekilth.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.BITE) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.currentPhase = null;
      this.leivekilth.setBiteState(LeivekilthEntity.BiteState.NONE.ordinal());
      this.leivekilth.clearHitEntities();
      this.leivekilth.clearActiveDamageParts();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 2) {
         switch (this.currentPhase) {
            case LEFT:
               this.leivekilth.setTargetRotation(this.targetYaw, 0.0F, 15, AbstractLargeMonster.TurnDirection.LEFT, true);
               break;
            case RIGHT:
               this.leivekilth.setTargetRotation(this.targetYaw, 0.0F, 15, AbstractLargeMonster.TurnDirection.RIGHT, true);
         }
      }

      if (this.tickCount >= 3 && this.tickCount < 10 && this.currentPhase != LeivekilthBiteGoal.Phase.FRONT) {
         double radians = Math.toRadians((double)this.targetYaw);
         double x = -Math.sin(radians);
         double z = Math.cos(radians);
         Vec3 backward = new Vec3(x, 0.0, z).normalize().scale(-0.5);
         this.leivekilth.setDeltaMovement(backward);
      }

      if (this.currentPhase == LeivekilthBiteGoal.Phase.FRONT) {
         if (this.tickCount == 4) {
            this.leivekilth
               .level()
               .playSound(
                  null,
                  this.leivekilth.getX(),
                  this.leivekilth.getY(),
                  this.leivekilth.getZ(),
                  (SoundEvent)ModSounds.LEIVEKILTH_BITE.get(),
                  this.leivekilth.getSoundSource(),
                  2.0F,
                  1.0F
               );
         }

         if (this.tickCount == 10) {
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 0.25)
               .breakShield(100)
               .stun(35)
               .build();
            this.leivekilth.setActivePartAttack(attackDefinition);
            this.leivekilth.addActiveDamagePart(this.leivekilth.left_forearm);
            this.leivekilth.addActiveDamagePart(this.leivekilth.right_forearm);
            this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 4.0), 6.0, 6.0, 6.0, attackDefinition);
         }

         if (this.tickCount >= 9 && this.tickCount < 20) {
            Vec3 direction = this.leivekilth.getLookAngle().normalize().scale(1.0);
            this.leivekilth.setDeltaMovement(direction);
            if (this.tickCount < 18) {
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(2.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 0.25)
                  .breakShield(100)
                  .stun(35)
                  .build();
               this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 4.0), 6.0, 6.0, 6.0, attackDefinition);
            }
         }

         if (this.tickCount == 20) {
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(3.0F)
               .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.5)
               .breakShield(100)
               .stun(35)
               .build();
            this.leivekilth.clearHitEntities();
            this.leivekilth.clearActiveDamageParts();
            this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 5.0), 6.0, 10.0, 6.0, attackDefinition);
            this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -4.0), 2.0F, 120);
            this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -8.0), 2.0F, 120);
            this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -12.0), 2.0F, 120);
            this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -18.0), 2.0F, 120);
            this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, -4.0), 3.0F, 5, 2, 0);
            this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, -8.0), 3.0F, 5, 2, 0);
            this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, -12.0), 3.0F, 5, 2, 0);
            this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, -16.0), 3.0F, 5, 2, 0);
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
                  1.2F
               );
         }
      } else {
         if (this.tickCount == 9) {
            this.leivekilth
               .level()
               .playSound(
                  null,
                  this.leivekilth.getX(),
                  this.leivekilth.getY(),
                  this.leivekilth.getZ(),
                  (SoundEvent)ModSounds.LEIVEKILTH_BITE.get(),
                  this.leivekilth.getSoundSource(),
                  2.0F,
                  1.0F
               );
         }

         if (this.tickCount == 15) {
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 0.25)
               .breakShield(100)
               .stun(35)
               .build();
            this.leivekilth.setActivePartAttack(attackDefinition);
            this.leivekilth.addActiveDamagePart(this.leivekilth.left_forearm);
            this.leivekilth.addActiveDamagePart(this.leivekilth.right_forearm);
            this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 4.0), 6.0, 6.0, 6.0, attackDefinition);
         }

         if (this.tickCount >= 14 && this.tickCount < 25) {
            Vec3 direction = this.leivekilth.getLookAngle().normalize().scale(1.0);
            this.leivekilth.setDeltaMovement(direction);
            if (this.tickCount < 18) {
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(2.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 0.25)
                  .breakShield(100)
                  .stun(35)
                  .build();
               this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 4.0), 6.0, 6.0, 6.0, attackDefinition);
            }
         }

         if (this.tickCount == 25) {
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(3.0F)
               .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.5)
               .breakShield(100)
               .stun(35)
               .build();
            this.leivekilth.clearHitEntities();
            this.leivekilth.clearActiveDamageParts();
            this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 5.0), 6.0, 10.0, 6.0, attackDefinition);
            this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -4.0), 2.0F, 120);
            this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -8.0), 2.0F, 120);
            this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -12.0), 2.0F, 120);
            this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -18.0), 2.0F, 120);
            this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, -4.0), 3.0F, 5, 2, 0);
            this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, -8.0), 3.0F, 5, 2, 0);
            this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, -12.0), 3.0F, 5, 2, 0);
            this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, -16.0), 3.0F, 5, 2, 0);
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
                  1.2F
               );
         }
      }

      if (this.tickCount == 40 && this.currentPhase == LeivekilthBiteGoal.Phase.FRONT) {
         this.isExecuting = false;
      }

      if (this.tickCount == 45 && this.currentPhase != LeivekilthBiteGoal.Phase.FRONT) {
         this.isExecuting = false;
      }
   }

   private static enum Phase {
      FRONT,
      LEFT,
      RIGHT;
   }
}
