package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class SkrytheAerialAssaultGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private float targetYaw = 0.0F;
   private Vec3 diveDirection = Vec3.ZERO;
   private Vec3 roarDirection = Vec3.ZERO;
   private Vec3 slideDirection = Vec3.ZERO;
   private SkrytheAerialAssaultGoal.Phase currentPhase;
   private boolean isExecuting = false;

   public SkrytheAerialAssaultGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AERIAL_ASSAULT;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AERIAL_ASSAULT;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.getNavigation().stop();
      this.skrythe.setRotationManual(true);
      this.skrythe.setDeltaMovement(Vec3.ZERO);
      this.skrythe.setAerialAssaultState(SkrytheEntity.AerialAssaultState.RISE.ordinal());
      this.currentPhase = SkrytheAerialAssaultGoal.Phase.RISE;
      this.skrythe
         .level()
         .playSound(
            null,
            this.skrythe.getX(),
            this.skrythe.getY(),
            this.skrythe.getZ(),
            (SoundEvent)ModSounds.SKRYTHE_AERIAL_ASSAULT_RISE.get(),
            this.skrythe.getSoundSource(),
            3.0F,
            1.0F
         );
      this.skrythe.resetPartOffsets();
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AERIAL_ASSAULT) {
         this.skrythe.setRotationManual(false);
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.skrythe.setAerialAssaultState(SkrytheEntity.AerialAssaultState.NONE.ordinal());
      this.currentPhase = null;
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case RISE:
            if (this.tickCount == 1) {
               this.targetYaw = this.skrythe.getPredictedAngle(1);
               this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 25);
            }

            if (this.tickCount >= 20 && this.tickCount < 35) {
               this.skrythe.setDeltaMovement(this.skrythe.getDeltaMovement().add(0.0, 0.4, 0.0));
            }

            if (this.tickCount == 35) {
               this.skrythe.setDeltaMovement(new Vec3(0.0, 0.02, 0.0));
               this.roarDirection = this.skrythe.getPredictedDirection(this.skrythe.getEyePosition(), 20);
               this.targetYaw = this.skrythe.getYawFromDirection(this.roarDirection);
               this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 40);
               this.skrythe.setPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 0.0, 0.0));
            }

            if (this.tickCount == 55) {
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
               this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, -0.5, 0.0));
               this.skrythe
                  .spawnShockwave(
                     this.skrythe.getEyePosition().add(this.skrythe.getLookAngle().scale(5.0).add(new Vec3(0.0, 1.0, 0.0))),
                     this.skrythe.getYRot(),
                     this.skrythe.getXRot(),
                     25.0F,
                     0.0F,
                     40
                  );
            }

            if (this.tickCount >= 55 && this.tickCount < 87) {
               LivingEntity target = this.skrythe.getTarget();
               if (target == null) {
                  return;
               }

               this.roarDirection = this.skrythe.getPredictedHorizontalDirection(20);
               this.targetYaw = this.skrythe.getYawFromDirection(this.roarDirection);
               this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 5);
               int PROJECTILES_TO_FIRE = 3;
               double SPREAD = 0.2;
               double SPEED = 1.8;
               Vec3 mouthPos = this.skrythe.getEyePosition().add(this.skrythe.getLookAngle().scale(5.0).add(new Vec3(0.0, 1.0, 0.0)));
               Vec3 directionToTarget = target.position().subtract(mouthPos).normalize();

               for (int i = 0; i < 3; i++) {
                  double spreadX = this.skrythe.getRandom().nextGaussian() * 0.2;
                  double spreadY = this.skrythe.getRandom().nextGaussian() * 0.2;
                  double spreadZ = this.skrythe.getRandom().nextGaussian() * 0.2;
                  Vec3 fireVelocity = directionToTarget.add(spreadX, spreadY, spreadZ).normalize().scale(1.8);
                  this.skrythe.fireSoundSphere(mouthPos, fireVelocity);
               }
            }

            if (this.tickCount >= 87) {
               this.currentPhase = SkrytheAerialAssaultGoal.Phase.TRANSITION;
               this.skrythe.setAerialAssaultState(SkrytheEntity.AerialAssaultState.TRANSITION.ordinal());
               this.tickCount = 0;
            }
            break;
         case TRANSITION:
            if (this.tickCount >= 5) {
               this.currentPhase = SkrytheAerialAssaultGoal.Phase.DIVE;
               this.skrythe.setAerialAssaultState(SkrytheEntity.AerialAssaultState.DIVE.ordinal());
               this.tickCount = 0;
            }
            break;
         case DIVE:
            this.skrythe.setPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, -5.0, 0.0));
            AttackDefinition attackDefinitionx = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 5.0)
               .stun(35)
               .build();
            this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), Vec3.ZERO, 10.0, 10.0, 10.0, attackDefinitionx);
            if (this.tickCount == 1) {
               Vec3 horizontalDirection = this.skrythe.getPredictedHorizontalDirection(1);
               float diveAnglePitch = -45.0F;
               this.diveDirection = new Vec3(
                     horizontalDirection.x, Math.tan((double)(diveAnglePitch * (float) (Math.PI / 180.0))), horizontalDirection.z
                  )
                  .normalize();
               this.targetYaw = this.skrythe.getYawFromDirection(this.diveDirection);
               double initialDiveSpeed = 2.0;
               this.skrythe.setDeltaMovement(this.diveDirection.scale(initialDiveSpeed));
            }

            if (this.tickCount > 1) {
               this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 5);
               this.skrythe.setDeltaMovement(this.diveDirection.scale(2.0));
            }

            BlockPos posBelow = this.skrythe.blockPosition().below(2);
            if (this.tickCount > 10 && (!this.skrythe.level().getBlockState(posBelow).isAir() || this.skrythe.onGround())) {
               Vec3 currentVelocity = this.skrythe.getDeltaMovement();
               this.slideDirection = new Vec3(currentVelocity.x, 0.0, currentVelocity.z);
               this.currentPhase = SkrytheAerialAssaultGoal.Phase.CRASH;
               this.skrythe.setAerialAssaultState(SkrytheEntity.AerialAssaultState.CRASH.ordinal());
               this.tickCount = 0;
               this.skrythe
                  .level()
                  .playSound(
                     null,
                     this.skrythe.getX(),
                     this.skrythe.getY(),
                     this.skrythe.getZ(),
                     (SoundEvent)ModSounds.SKRYTHE_AERIAL_ASSAULT_CRASH.get(),
                     this.skrythe.getSoundSource(),
                     2.0F,
                     1.0F
                  );
               this.skrythe.disableFly();
            }
            break;
         case CRASH:
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 5.0)
               .ignoreShield()
               .stun(35)
               .build();
            if (this.tickCount >= 1 && this.tickCount <= 10) {
               this.skrythe.setPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, -2.0, 0.0));
               this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), Vec3.ZERO, 20.0, 10.0, 15.0, attackDefinition);
            } else {
               this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), Vec3.ZERO, 10.0, 10.0, 10.0, attackDefinition);
            }

            double FRICTION = 0.95;
            this.skrythe.setDeltaMovement(this.slideDirection);
            this.slideDirection = this.slideDirection.scale(0.95);
            this.skrythe.spawnGroundEffects(Vec3.ZERO, 5.0F, 5, 0, 0);
            if (this.tickCount > 20) {
               this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 0.5, 0.0));
            }

            if (this.tickCount > 25) {
               this.isExecuting = false;
               this.skrythe.disableFly();
            }
      }
   }

   private static enum Phase {
      RISE,
      TRANSITION,
      DIVE,
      CRASH;
   }
}
