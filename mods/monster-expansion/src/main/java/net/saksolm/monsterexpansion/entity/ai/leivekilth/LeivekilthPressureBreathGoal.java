package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class LeivekilthPressureBreathGoal extends Goal {
   private final LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private LeivekilthPressureBreathGoal.Phase currentPhase = null;
   private float targetYaw = 0.0F;
   private boolean isExecuting = false;

   public LeivekilthPressureBreathGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.PRESSURE_BREATH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.PRESSURE_BREATH;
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
         this.currentPhase = LeivekilthPressureBreathGoal.Phase.FRONT;
         this.leivekilth.setPressureBreathState(LeivekilthEntity.PressureBreathState.FRONT.ordinal());
      } else if (this.leivekilth.isPositionOnLeft(this.leivekilth.getPredictedTargetPosition(this.leivekilth.getTarget(), 5))) {
         this.currentPhase = LeivekilthPressureBreathGoal.Phase.LEFT;
         this.leivekilth.setPressureBreathState(LeivekilthEntity.PressureBreathState.LEFT.ordinal());
      } else {
         this.currentPhase = LeivekilthPressureBreathGoal.Phase.RIGHT;
         this.leivekilth.setPressureBreathState(LeivekilthEntity.PressureBreathState.RIGHT.ordinal());
      }

      this.leivekilth
         .level()
         .playSound(
            null,
            this.leivekilth.getX(),
            this.leivekilth.getY(),
            this.leivekilth.getZ(),
            (SoundEvent)ModSounds.LEIVEKILTH_ICE_CHARGE.get(),
            this.leivekilth.getSoundSource(),
            3.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.PRESSURE_BREATH) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.currentPhase = null;
      this.leivekilth.setPressureBreathState(LeivekilthEntity.PressureBreathState.NONE.ordinal());
      this.leivekilth.togglePressureBreath(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 1) {
         switch (this.currentPhase) {
            case LEFT:
               this.leivekilth.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.LEFT, true);
               break;
            case RIGHT:
               this.leivekilth.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.RIGHT, true);
               break;
            default:
               this.leivekilth.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
         }
      }

      if (this.tickCount >= 1 && this.tickCount < 8) {
         double radians = Math.toRadians((double)this.targetYaw);
         double x = -Math.sin(radians);
         double z = Math.cos(radians);
         Vec3 backward = new Vec3(x, 0.0, z).normalize().scale(-0.5);
         this.leivekilth.setDeltaMovement(backward);
      }

      if (this.tickCount == 19) {
         this.leivekilth
            .level()
            .playSound(
               null,
               this.leivekilth.getX(),
               this.leivekilth.getY(),
               this.leivekilth.getZ(),
               (SoundEvent)ModSounds.LEIVEKILTH_PRESSURE_BREATH.get(),
               this.leivekilth.getSoundSource(),
               3.0F,
               1.0F
            );
      }

      if (this.tickCount >= 19 && this.tickCount <= 60) {
         this.leivekilth.togglePressureBreath(true);
      } else {
         this.leivekilth.togglePressureBreath(false);
      }

      if (this.tickCount >= 19 && this.tickCount <= 22) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(3.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
            .addEffect(new MobEffectInstance((MobEffect)ModEffects.FROSTVEIN.get(), 400, 0, false, false, true), 0.5F)
            .withElement(DamageTypes.ElementType.ICE)
            .stun(55)
            .build();
         this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 4.0, 30.0), 8.0, 8.0, 56.0, attackDefinition);
      }

      if (this.tickCount == 65) {
         this.isExecuting = false;
      }
   }

   private static enum Phase {
      FRONT,
      LEFT,
      RIGHT;
   }
}
