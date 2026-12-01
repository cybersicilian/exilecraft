package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class IgnathosChargeGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private IgnathosChargeGoal.Phase currentPhase;
   private Vec3 chargeDirection;
   private boolean isExecuting = false;

   public IgnathosChargeGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.CHARGE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.CHARGE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      if (this.ignathos.countUsageInLast(IgnathosEntity.Ability.CHARGE, 2) >= 2) {
         this.currentPhase = IgnathosChargeGoal.Phase.CHARGE;
         this.ignathos.setChargeState(IgnathosEntity.ChargeState.CHARGE.ordinal());
      } else {
         this.currentPhase = IgnathosChargeGoal.Phase.START;
         this.ignathos.setChargeState(IgnathosEntity.ChargeState.START.ordinal());
      }

      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.ignathos.startTrackingEntity(this.ignathos.getTarget(), 10, 10.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.currentPhase = null;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.CHARGE) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setChargeState(IgnathosEntity.ChargeState.NONE.ordinal());
      this.ignathos.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case START:
            if (this.tickCount == 1) {
               this.ignathos
                  .level()
                  .playSound(
                     null,
                     this.ignathos.getX(),
                     this.ignathos.getY(),
                     this.ignathos.getZ(),
                     (SoundEvent)ModSounds.IGNATHOS_SOUND2.get(),
                     this.ignathos.getSoundSource(),
                     3.0F,
                     1.0F
                  );
            }

            if (this.tickCount >= 6) {
               this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(0.9F));
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(1.5F)
                  .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
                  .breakShield(100)
                  .stun(35)
                  .build();
               this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(0.0, 0.0, 0.0), 7.0, 10.0, 8.0, attackDefinition);
            }

            if (this.ignathos.hasFuel()) {
               if (this.tickCount == 10 || this.tickCount == 20 || this.tickCount == 30) {
                  this.ignathos.shootFlameGlob(new Vec3(2.0, 2.0, 2.0));
               } else if (this.tickCount == 15 || this.tickCount == 25 || this.tickCount == 35) {
                  this.ignathos.shootFlameGlob(new Vec3(-2.0, 2.0, 2.0));
               }
            }

            if ((this.tickCount == 20 || this.tickCount == 30)
               && (
                  this.ignathos.getTargetRelativePosition(this.ignathos.getTarget()) == AbstractLargeMonster.RelativePosition.BACK
                     || this.ignathos.getTargetRelativePosition(this.ignathos.getTarget()) == AbstractLargeMonster.RelativePosition.BACK_LEFT
                     || this.ignathos.getTargetRelativePosition(this.ignathos.getTarget()) == AbstractLargeMonster.RelativePosition.BACK_RIGHT
               )) {
               this.chargeDirection = new Vec3(this.ignathos.getLookAngle().x, 0.0, this.ignathos.getLookAngle().z).normalize();
               this.tickCount = 0;
               if (this.ignathos.isEnraged()) {
                  this.currentPhase = IgnathosChargeGoal.Phase.TURN;
                  this.ignathos.setChargeState(IgnathosEntity.ChargeState.TURN.ordinal());
                  this.ignathos.setTargetRotation(this.ignathos.yBodyRot + 180.0F, 0.0F, 14, AbstractLargeMonster.TurnDirection.LEFT, true);
               } else {
                  this.currentPhase = IgnathosChargeGoal.Phase.SLIDE;
                  this.ignathos.setChargeState(IgnathosEntity.ChargeState.SLIDE.ordinal());
               }

               this.ignathos.setScaledHorizontalDeltaMovement(this.chargeDirection.scale(1.5));
            }

            if (this.tickCount >= 40) {
               this.chargeDirection = new Vec3(this.ignathos.getLookAngle().x, 0.0, this.ignathos.getLookAngle().z).normalize();
               this.tickCount = 0;
               if (this.ignathos.isEnraged()) {
                  this.currentPhase = IgnathosChargeGoal.Phase.TURN;
                  this.ignathos.setChargeState(IgnathosEntity.ChargeState.TURN.ordinal());
                  this.ignathos.setTargetRotation(this.ignathos.yBodyRot + 180.0F, 0.0F, 14, AbstractLargeMonster.TurnDirection.LEFT, true);
               } else {
                  this.currentPhase = IgnathosChargeGoal.Phase.SLIDE;
                  this.ignathos.setChargeState(IgnathosEntity.ChargeState.SLIDE.ordinal());
               }

               this.ignathos.setScaledHorizontalDeltaMovement(this.chargeDirection.scale(1.5));
            }
            break;
         case CHARGE:
            this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(0.9F));
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(1.5F)
               .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
               .breakShield(100)
               .stun(35)
               .build();
            this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(0.0, 0.0, 0.0), 8.0, 10.0, 8.0, attackDefinition);
            if (this.ignathos.hasFuel()) {
               if (this.tickCount == 4 || this.tickCount == 14 || this.tickCount == 24) {
                  this.ignathos.shootFlameGlob(new Vec3(2.0, 2.0, 2.0));
               } else if (this.tickCount == 9 || this.tickCount == 19 || this.tickCount == 29) {
                  this.ignathos.shootFlameGlob(new Vec3(-2.0, 2.0, 2.0));
               }
            }

            if ((this.tickCount == 15 || this.tickCount == 25)
               && (
                  this.ignathos.getTargetRelativePosition(this.ignathos.getTarget()) == AbstractLargeMonster.RelativePosition.BACK
                     || this.ignathos.getTargetRelativePosition(this.ignathos.getTarget()) == AbstractLargeMonster.RelativePosition.BACK_LEFT
                     || this.ignathos.getTargetRelativePosition(this.ignathos.getTarget()) == AbstractLargeMonster.RelativePosition.BACK_RIGHT
               )) {
               this.chargeDirection = new Vec3(this.ignathos.getLookAngle().x, 0.0, this.ignathos.getLookAngle().z).normalize();
               this.tickCount = 0;
               if (this.ignathos.isEnraged()) {
                  this.currentPhase = IgnathosChargeGoal.Phase.TURN;
                  this.ignathos.setChargeState(IgnathosEntity.ChargeState.TURN.ordinal());
                  this.ignathos.setTargetRotation(this.ignathos.yBodyRot + 180.0F, 0.0F, 14, AbstractLargeMonster.TurnDirection.LEFT, true);
               } else {
                  this.currentPhase = IgnathosChargeGoal.Phase.SLIDE;
                  this.ignathos.setChargeState(IgnathosEntity.ChargeState.SLIDE.ordinal());
               }

               this.ignathos.setScaledHorizontalDeltaMovement(this.chargeDirection.scale(1.5));
            }

            if (this.tickCount >= 35) {
               this.chargeDirection = new Vec3(this.ignathos.getLookAngle().x, 0.0, this.ignathos.getLookAngle().z).normalize();
               this.tickCount = 0;
               if (this.ignathos.isEnraged()) {
                  this.currentPhase = IgnathosChargeGoal.Phase.TURN;
                  this.ignathos.setChargeState(IgnathosEntity.ChargeState.TURN.ordinal());
                  this.ignathos.setTargetRotation(this.ignathos.yBodyRot + 180.0F, 0.0F, 14, AbstractLargeMonster.TurnDirection.LEFT, true);
               } else {
                  this.currentPhase = IgnathosChargeGoal.Phase.SLIDE;
                  this.ignathos.setChargeState(IgnathosEntity.ChargeState.SLIDE.ordinal());
               }

               this.ignathos.setScaledHorizontalDeltaMovement(this.chargeDirection.scale(1.5));
            }
            break;
         case SLIDE:
            if (this.tickCount == 5) {
               this.ignathos
                  .level()
                  .playSound(
                     null,
                     this.ignathos.getX(),
                     this.ignathos.getY(),
                     this.ignathos.getZ(),
                     (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(),
                     this.ignathos.getSoundSource(),
                     2.0F,
                     1.0F
                  );
               this.ignathos.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 3.0), 2.0F, 240);
               this.ignathos.spawnGroundEffects(new Vec3(0.0, 0.0, 3.0), 4.0F, 20, 5, 1);
               AttackDefinition attackDefinition2 = new AttackDefinition.Builder()
                  .damage(2.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 1.0)
                  .breakShield(100)
                  .stun(45)
                  .build();
               this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(0.0, 0.0, 3.0), 8.0, 10.0, 8.0, attackDefinition2);
            }

            if (this.tickCount <= 15) {
               float slideSpeed = 0.75F * (1.0F - (float)this.tickCount / 15.0F);
               this.ignathos.setScaledHorizontalDeltaMovement(this.chargeDirection.scale((double)Math.max(slideSpeed, 0.05F)));
            } else {
               this.ignathos.setDeltaMovement(Vec3.ZERO);
            }

            if (this.tickCount >= 35) {
               this.isExecuting = false;
            }
            break;
         case TURN:
            this.ignathos.spawnGroundEffects(new Vec3(0.0, 0.0, 0.0), 4.0F, 5, 2, 0);
            if (this.tickCount <= 5) {
               float slideSpeed = 0.9F * (1.0F - (float)this.tickCount / 10.0F);
               this.ignathos.setScaledHorizontalDeltaMovement(this.chargeDirection.scale((double)Math.max(slideSpeed, 0.05F)));
            }

            if (this.tickCount >= 6) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      START,
      CHARGE,
      SLIDE,
      TURN;
   }
}
