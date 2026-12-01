package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.core.Direction.Axis;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class SkrytheRushGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isAbilityEnraged = false;
   private SkrytheRushGoal.EnragedPhase currentPhase;
   private Vec3 direction;
   private float targetYaw;
   private boolean isExecuting = false;
   private boolean hasHitTarget = false;
   private int hitCount = 0;
   private final double SPEED = 0.8;

   public SkrytheRushGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.RUSH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.RUSH;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.hasHitTarget = false;
      this.isAbilityEnraged = this.skrythe.isAbilityEnraged();
      this.currentPhase = SkrytheRushGoal.EnragedPhase.BASE;
      this.skrythe.setEnragedRushState(SkrytheEntity.EnragedRushState.BASE.ordinal());
      this.direction = this.skrythe.getPredictedHorizontalDirection(20);
      this.targetYaw = this.skrythe.getPredictedAngle(20);
      this.skrythe.resetPartOffsets();
      this.hitCount = 0;
      this.skrythe.setRotationManual(true);
      this.skrythe.getNavigation().stop();
      this.skrythe.setRotationManual(true);
      this.skrythe
         .level()
         .playSound(
            null,
            this.skrythe.getX(),
            this.skrythe.getY(),
            this.skrythe.getZ(),
            (SoundEvent)ModSounds.SKRYTHE_RUSH.get(),
            this.skrythe.getSoundSource(),
            1.5F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.RUSH) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
         this.skrythe.setRotationManual(false);
      }

      this.skrythe.setEnragedRushState(SkrytheEntity.EnragedRushState.NONE.ordinal());
      this.targetYaw = this.skrythe.getPredictedAngle(20);
      this.direction = this.skrythe.getPredictedHorizontalDirection(20);
      this.currentPhase = null;
      this.skrythe.setDeltaMovement(Vec3.ZERO);
   }

   public void tick() {
      this.tickCount++;
      AttackDefinition attackDefinition = new AttackDefinition.Builder()
         .damage(2.0F)
         .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 3.0)
         .breakShield(100)
         .stun(25)
         .build();
      AttackDefinition enragedAttackDefinition = new AttackDefinition.Builder()
         .damage(2.0F)
         .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 5.0)
         .ignoreShield()
         .stun(35)
         .build();
      if (!this.isAbilityEnraged) {
         if (this.tickCount >= 1 && this.tickCount <= 15) {
            this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, -0.15, 0.0));
         }

         if (this.tickCount == 18) {
            this.direction = this.skrythe.getPredictedHorizontalDirection(20);
            this.targetYaw = this.skrythe.getPredictedAngle(20);
            this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
         }

         if (this.tickCount > 18 && this.tickCount < 40) {
            Vec3 speedVec = this.direction.scale(0.8);
            this.skrythe.setDeltaMovement(speedVec.get(Axis.X), this.skrythe.getDeltaMovement().get(Axis.Y), speedVec.get(Axis.Z));
            this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 4.0), 10.0, 8.0, 6.0, enragedAttackDefinition);
         }

         if (this.tickCount == 35) {
            this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 1.0, 0.0));
         }

         if (this.tickCount == 40) {
            this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 1.0, 0.0));
         }

         if (this.tickCount == 42) {
            this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 1.0, 0.0));
         }

         if (this.tickCount > 50) {
            this.isExecuting = false;
         }
      } else {
         switch (this.currentPhase) {
            case BASE:
               if (this.tickCount >= 1 && this.tickCount <= 15) {
                  this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, -0.15, 0.0));
               }

               if (this.tickCount == 18) {
                  this.direction = this.skrythe.getPredictedHorizontalDirection(20);
                  this.targetYaw = this.skrythe.getPredictedAngle(20);
                  this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
               }

               if (this.tickCount > 18 && this.tickCount < 40) {
                  Vec3 speedVec = this.direction.scale(0.8);
                  this.skrythe.setDeltaMovement(speedVec.get(Axis.X), this.skrythe.getDeltaMovement().get(Axis.Y), speedVec.get(Axis.Z));
                  if (this.skrythe.isTargetInOrientedBox(this.skrythe.getTarget(), Vec3.ZERO, 10.0, 8.0, 10.0)) {
                     this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 4.0), 10.0, 8.0, 6.0, enragedAttackDefinition);
                     this.hasHitTarget = true;
                  }
               }

               if (this.tickCount == 35) {
                  this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 1.0, 0.0));
               }

               if (this.tickCount == 40) {
                  this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 1.0, 0.0));
               }

               if (this.tickCount == 42) {
                  this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 1.0, 0.0));
               }

               if (this.tickCount == 45) {
                  this.tickCount = 0;
                  this.currentPhase = this.hasHitTarget ? SkrytheRushGoal.EnragedPhase.END : SkrytheRushGoal.EnragedPhase.SLIDE;
                  this.skrythe
                     .setEnragedRushState(this.hasHitTarget ? SkrytheEntity.EnragedRushState.END.ordinal() : SkrytheEntity.EnragedRushState.SLIDE.ordinal());
               }
               break;
            case SLIDE:
               this.skrythe.spawnGroundEffects(Vec3.ZERO, 5.0F, 2, 0, 0);
               if (this.tickCount == 1) {
                  this.skrythe
                     .level()
                     .playSound(
                        null,
                        this.skrythe.getX(),
                        this.skrythe.getY(),
                        this.skrythe.getZ(),
                        (SoundEvent)ModSounds.SKRYTHE_ENRAGED_RUSH_SLIDE.get(),
                        this.skrythe.getSoundSource(),
                        1.35F,
                        1.0F
                     );
                  this.skrythe.setPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 2.0, 0.0));
               }

               double slideSpeed = Mth.lerp((double)((float)this.tickCount / 13.0F), 0.8, 0.0);
               this.skrythe.setDeltaMovement(this.direction.scale(slideSpeed));
               if (this.tickCount > 10) {
                  this.tickCount = 0;
                  this.currentPhase = SkrytheRushGoal.EnragedPhase.TURN;
                  this.skrythe.setEnragedRushState(SkrytheEntity.EnragedRushState.TURN.ordinal());
               }
               break;
            case TURN:
               this.skrythe.resetPartOffsets();
               if (this.tickCount == 1) {
                  this.targetYaw = this.skrythe.getPredictedAngle(1);
                  this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
               }

               if (this.tickCount > 15) {
                  this.tickCount = 0;
                  this.currentPhase = SkrytheRushGoal.EnragedPhase.RE_RUSH;
                  this.skrythe.setEnragedRushState(SkrytheEntity.EnragedRushState.RE_RUSH.ordinal());
               }
               break;
            case RE_RUSH:
               if (this.tickCount >= 1 && this.tickCount <= 5) {
                  this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, -0.5, 0.0));
               }

               if (this.tickCount == 1) {
                  this.hitCount++;
                  this.direction = this.skrythe.getPredictedHorizontalDirection(10);
                  this.targetYaw = this.skrythe.getPredictedAngle(10);
                  this.skrythe.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
                  this.skrythe
                     .level()
                     .playSound(
                        null,
                        this.skrythe.getX(),
                        this.skrythe.getY(),
                        this.skrythe.getZ(),
                        (SoundEvent)ModSounds.SKRYTHE_ENRAGED_RUSH_RERUSH.get(),
                        this.skrythe.getSoundSource(),
                        1.5F,
                        1.0F
                     );
               }

               if (this.tickCount > 5 && this.tickCount < 30) {
                  Vec3 speedVec = this.direction.scale(1.2000000000000002);
                  this.skrythe.setDeltaMovement(speedVec.get(Axis.X), this.skrythe.getDeltaMovement().get(Axis.Y), speedVec.get(Axis.Z));
                  if (this.skrythe.isTargetInOrientedBox(this.skrythe.getTarget(), Vec3.ZERO, 10.0, 8.0, 10.0)) {
                     this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 4.0), 10.0, 8.0, 6.0, enragedAttackDefinition);
                     this.hasHitTarget = true;
                  }
               }

               if (this.tickCount > 20 && this.tickCount < 25) {
                  this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 0.5, 0.0));
               }

               if (this.tickCount == 25) {
                  this.tickCount = 0;
                  if (this.hitCount >= 3) {
                     this.hasHitTarget = true;
                  }

                  this.currentPhase = this.hasHitTarget ? SkrytheRushGoal.EnragedPhase.END : SkrytheRushGoal.EnragedPhase.SLIDE;
                  this.skrythe
                     .setEnragedRushState(this.hasHitTarget ? SkrytheEntity.EnragedRushState.END.ordinal() : SkrytheEntity.EnragedRushState.SLIDE.ordinal());
               }
               break;
            case END:
               this.skrythe.resetPartOffsets();
               if (this.tickCount > 10) {
                  this.isExecuting = false;
               }
         }
      }
   }

   private static enum EnragedPhase {
      BASE,
      SLIDE,
      TURN,
      RE_RUSH,
      END;
   }
}
