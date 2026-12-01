package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class IgnathosMultiSpitGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private IgnathosMultiSpitGoal.Phase currentPhase = null;
   private LivingEntity shootTarget = null;
   private int shotsFired = 0;
   private int targetIndex = 1;
   private boolean isGoingLeft = false;
   private boolean isGoingFront = false;
   private float currentTurnYaw = 0.0F;
   private boolean lastSpitWasLeft = false;
   private boolean lastSpitWasFront = false;
   private int maxShots = 4;
   private static final float MAX_TURN_DEGREES = 100.0F;

   public IgnathosMultiSpitGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.MULTI_SPIT;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.MULTI_SPIT;
   }

   public void start() {
      this.tickCount = 0;
      this.shotsFired = 0;
      this.targetIndex = 1;
      this.isExecuting = true;
      this.currentPhase = IgnathosMultiSpitGoal.Phase.START;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.START.ordinal());
      this.shootTarget = this.resolveTarget(1);
      this.ignathos.setLookAt(this.shootTarget);
      if (!this.ignathos.isTempered()) {
         this.maxShots = 4;
      } else if (this.ignathos.isEnraged()) {
         this.maxShots = 6;
      } else {
         this.maxShots = 5;
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.currentPhase = null;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.MULTI_SPIT) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.NONE.ordinal());
      this.ignathos.setRotationManual(false);
      this.ignathos.stopLooking();
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case START:
            if (this.tickCount <= 6) {
               this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(-0.2));
            }

            if (this.tickCount == 7) {
               this.ignathos
                  .setTargetRotation(this.ignathos.getPredictedAngle(3, this.shootTarget), 0.0F, 14, AbstractLargeMonster.TurnDirection.SHORTEST, true);
            }

            if (this.tickCount >= 11 && this.tickCount <= 13) {
               this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(0.5));
            }

            if (this.tickCount == 13) {
               this.shootAt(this.shootTarget);
            }

            if (this.tickCount >= 17) {
               this.tickCount = 0;
               this.currentPhase = IgnathosMultiSpitGoal.Phase.SPIT;
               this.targetIndex = this.targetIndex == 1 ? 2 : 1;
               LivingEntity nextTarget = this.ignathos.findNthHighestThreat(this.targetIndex);
               this.shootTarget = nextTarget != null && nextTarget.isAlive() ? nextTarget : this.resolveTarget(1);
               this.beginSpitRound();
            }
            break;
         case SPIT:
            this.ignathos.setLookAt(this.shootTarget);
            if (this.tickCount <= 3 && !this.isGoingFront) {
               double yawRad = (double)this.currentTurnYaw * (Math.PI / 180.0);
               Vec3 turnForward = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
               Vec3 strafeDir = turnForward.cross(new Vec3(0.0, 1.0, 0.0));
               this.ignathos.setScaledHorizontalDeltaMovement(strafeDir.scale(this.isGoingLeft ? -1.0 : 1.0).scale(0.3F));
            }

            if (this.tickCount == 4) {
               this.ignathos.setDeltaMovement(Vec3.ZERO);
            }

            if (this.tickCount >= 5 && this.tickCount <= 7) {
               this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(0.5));
            }

            if (this.tickCount == 7) {
               this.shootAt(this.shootTarget);
            }

            if (this.tickCount >= 15 && !this.ignathos.isTempered() || this.tickCount >= 12 && this.ignathos.isTempered()) {
               if (this.shotsFired >= this.maxShots) {
                  this.tickCount = 0;
                  if (this.ignathos.getRandom().nextBoolean() && this.ignathos.isEnraged()) {
                     this.currentPhase = IgnathosMultiSpitGoal.Phase.MEGA;
                     this.beginMegaRound();
                  } else {
                     this.currentPhase = IgnathosMultiSpitGoal.Phase.END;
                     this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.END.ordinal());
                     this.ignathos.stopLooking();
                  }
               } else {
                  this.tickCount = 0;
                  this.targetIndex = this.targetIndex == 1 ? 2 : 1;
                  LivingEntity nextTarget = this.ignathos.findNthHighestThreat(this.targetIndex);
                  this.shootTarget = nextTarget != null && nextTarget.isAlive() ? nextTarget : this.resolveTarget(1);
                  this.beginSpitRound();
               }
            }
            break;
         case MEGA:
            if (this.tickCount <= 9) {
               this.ignathos.setLookAt(this.shootTarget);
            }

            if (this.tickCount >= 7 && this.tickCount <= 9) {
               this.ignathos.setDeltaMovement(this.ignathos.getLookAngle().normalize().scale(0.1F).add(new Vec3(0.0, 0.25, 0.0)));
            }

            if (this.tickCount == 9) {
               this.ignathos.shootBigFlameGlobAt(this.shootTarget);
               this.ignathos.stopLooking();
            }

            if (this.tickCount == 35) {
               this.ignathos.setLookAt(this.shootTarget);
            }

            if (this.tickCount == 38) {
               this.ignathos
                  .level()
                  .playSound(
                     null,
                     this.ignathos.getX(),
                     this.ignathos.getY(),
                     this.ignathos.getZ(),
                     (SoundEvent)ModSounds.IGNATHOS_GROWL1.get(),
                     this.ignathos.getSoundSource(),
                     3.0F,
                     1.0F
                  );
            }

            if (this.tickCount >= 60) {
               this.isExecuting = false;
            }
            break;
         case END:
            if (this.tickCount >= 15) {
               this.isExecuting = false;
            }
      }
   }

   private void beginSpitRound() {
      Vec3 toTarget = this.shootTarget.position().subtract(this.ignathos.position()).normalize();
      double dot = toTarget.dot(this.ignathos.getLookAngle());
      float rawYaw = this.ignathos.getPredictedAngle(3, this.shootTarget);
      float clampedYaw = Mth.wrapDegrees(rawYaw);
      float bodyYaw = Mth.wrapDegrees(this.ignathos.yBodyRot);
      float delta = Mth.wrapDegrees(clampedYaw - bodyYaw);
      delta = Mth.clamp(delta, -100.0F, 100.0F);
      this.currentTurnYaw = Mth.wrapDegrees(bodyYaw + delta);
      if (dot > 0.8) {
         this.isGoingFront = true;
         this.isGoingLeft = false;
         this.lastSpitWasFront = true;
         this.lastSpitWasLeft = false;
         int prev = this.ignathos.getMultiSpitState();
         if (prev == IgnathosEntity.MultiSpitState.FRONT.ordinal()) {
            this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.FRONT2.ordinal());
         } else {
            this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.FRONT.ordinal());
         }

         this.ignathos.setTargetRotation(this.currentTurnYaw, 0.0F, 10, AbstractLargeMonster.TurnDirection.SHORTEST, true);
      } else if (this.ignathos.isTargetOnLeft(this.shootTarget)) {
         this.isGoingFront = false;
         this.isGoingLeft = true;
         this.lastSpitWasFront = false;
         this.lastSpitWasLeft = true;
         int prev = this.ignathos.getMultiSpitState();
         if (prev == IgnathosEntity.MultiSpitState.LEFT.ordinal()) {
            this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.LEFT2.ordinal());
         } else {
            this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.LEFT.ordinal());
         }

         this.ignathos.setTargetRotation(this.currentTurnYaw, 0.0F, 10, AbstractLargeMonster.TurnDirection.LEFT, true);
      } else {
         this.isGoingFront = false;
         this.isGoingLeft = false;
         this.lastSpitWasFront = false;
         this.lastSpitWasLeft = false;
         int prev = this.ignathos.getMultiSpitState();
         if (prev == IgnathosEntity.MultiSpitState.RIGHT.ordinal()) {
            this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.RIGHT2.ordinal());
         } else {
            this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.RIGHT.ordinal());
         }

         this.ignathos.setTargetRotation(this.currentTurnYaw, 0.0F, 10, AbstractLargeMonster.TurnDirection.RIGHT, true);
      }
   }

   private void beginMegaRound() {
      this.shootTarget = this.resolveTarget(1);
      Vec3 toTarget = this.shootTarget.position().subtract(this.ignathos.position()).normalize();
      double dot = toTarget.dot(this.ignathos.getLookAngle());
      float rawYaw = this.ignathos.getPredictedAngle(3, this.shootTarget);
      float clampedYaw = Mth.wrapDegrees(rawYaw);
      float bodyYaw = Mth.wrapDegrees(this.ignathos.yBodyRot);
      float delta = Mth.wrapDegrees(clampedYaw - bodyYaw);
      delta = Mth.clamp(delta, -100.0F, 100.0F);
      this.currentTurnYaw = Mth.wrapDegrees(bodyYaw + delta);
      if (dot > 0.8) {
         this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.MEGA_FRONT.ordinal());
         this.ignathos.setTargetRotation(this.currentTurnYaw, 0.0F, 10, AbstractLargeMonster.TurnDirection.SHORTEST, true);
      } else if (this.ignathos.isTargetOnLeft(this.shootTarget)) {
         this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.MEGA_LEFT.ordinal());
         this.ignathos.setTargetRotation(this.currentTurnYaw, 0.0F, 10, AbstractLargeMonster.TurnDirection.LEFT, true);
      } else {
         this.ignathos.setMultiSpitState(IgnathosEntity.MultiSpitState.MEGA_RIGHT.ordinal());
         this.ignathos.setTargetRotation(this.currentTurnYaw, 0.0F, 10, AbstractLargeMonster.TurnDirection.RIGHT, true);
      }
   }

   private void shootAt(LivingEntity target) {
      this.shotsFired++;
      if (target != null && target.isAlive()) {
         this.ignathos.shootFlameGlobAt(target);
      } else {
         this.ignathos.shootFlameGlob();
      }
   }

   private LivingEntity resolveTarget(int n) {
      LivingEntity t = this.ignathos.findNthHighestThreat(n);
      return t != null && t.isAlive() ? t : this.ignathos.getTarget();
   }

   private static enum Phase {
      START,
      SPIT,
      MEGA,
      END;
   }
}
