package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RakothSlamGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private float targetYaw;
   private RakothSlamGoal.Phase currentPhase;
   private boolean isExecuting = false;

   public RakothSlamGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rakoth.getTarget() != null && this.rakoth.getCurrentAbility() == RakothEntity.Ability.SLAM;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentAbility() == RakothEntity.Ability.SLAM;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.getNavigation().stop();
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.rakoth.setRotationManual(true);
      this.targetYaw = this.rakoth.getPredictedAngle(5, this.rakoth.getTarget());
      Vec3 vecToTarget = this.rakoth.getPredictedTargetPosition(this.rakoth.getTarget(), 5).subtract(this.rakoth.position()).normalize();
      double dotProduct = vecToTarget.dot(this.rakoth.getLookAngle());
      if (dotProduct > 0.8) {
         this.currentPhase = RakothSlamGoal.Phase.FRONT;
         this.rakoth.setSlamState(RakothEntity.SlamState.FRONT.ordinal());
      } else if (this.rakoth.isPositionOnLeft(this.rakoth.getPredictedTargetPosition(this.rakoth.getTarget(), 5))) {
         this.rakoth.setSlamState(RakothEntity.SlamState.LEFT.ordinal());
         this.currentPhase = RakothSlamGoal.Phase.LEFT;
      } else {
         this.rakoth.setSlamState(RakothEntity.SlamState.RIGHT.ordinal());
         this.currentPhase = RakothSlamGoal.Phase.RIGHT;
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      if (this.rakoth.getCurrentAbility() == RakothEntity.Ability.SLAM) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }

      this.rakoth.setRotationManual(false);
      this.currentPhase = null;
      this.rakoth.setSlamState(RakothEntity.SlamState.NONE.ordinal());
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case FRONT:
            if (this.tickCount == 1) {
               this.rakoth
                  .level()
                  .playSound(
                     null,
                     this.rakoth.getX(),
                     this.rakoth.getY(),
                     this.rakoth.getZ(),
                     (SoundEvent)ModSounds.GENERIC_LARGE_WHOOSH.get(),
                     this.rakoth.getSoundSource(),
                     2.0F,
                     1.0F
                  );
            }

            if (this.tickCount == 14) {
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(3.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.5)
                  .ignoreShield()
                  .stun(45)
                  .build();
               this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 10.0, 10.0, 10.0, attackDefinition);
               this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 4.0), 2.0F, 240);
               this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 4.0), 4.0F, 10, 20, 5);
               this.rakoth
                  .level()
                  .playSound(
                     null,
                     this.rakoth.getX(),
                     this.rakoth.getY(),
                     this.rakoth.getZ(),
                     (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
                     this.rakoth.getSoundSource(),
                     2.0F,
                     1.0F
                  );
            }

            if (this.tickCount == 25) {
               this.isExecuting = false;
            }
            break;
         case RIGHT:
            if (this.tickCount == 3) {
               this.rakoth
                  .level()
                  .playSound(
                     null,
                     this.rakoth.getX(),
                     this.rakoth.getY(),
                     this.rakoth.getZ(),
                     (SoundEvent)ModSounds.GENERIC_LARGE_WHOOSH.get(),
                     this.rakoth.getSoundSource(),
                     2.0F,
                     1.0F
                  );
            }

            if (this.tickCount == 5) {
               this.rakoth.setTargetRotation(this.targetYaw, 0.0F, 15, AbstractLargeMonster.TurnDirection.RIGHT, true);
            }

            if (this.tickCount == 18) {
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(3.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.5)
                  .ignoreShield()
                  .stun(45)
                  .build();
               this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 10.0, 10.0, 10.0, attackDefinition);
               this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 4.0), 2.0F, 240);
               this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 4.0), 4.0F, 10, 20, 5);
               this.rakoth
                  .level()
                  .playSound(
                     null,
                     this.rakoth.getX(),
                     this.rakoth.getY(),
                     this.rakoth.getZ(),
                     (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
                     this.rakoth.getSoundSource(),
                     2.0F,
                     1.0F
                  );
            }

            if (this.tickCount == 30) {
               this.isExecuting = false;
            }
            break;
         case LEFT:
            if (this.tickCount == 3) {
               this.rakoth
                  .level()
                  .playSound(
                     null,
                     this.rakoth.getX(),
                     this.rakoth.getY(),
                     this.rakoth.getZ(),
                     (SoundEvent)ModSounds.GENERIC_LARGE_WHOOSH.get(),
                     this.rakoth.getSoundSource(),
                     2.0F,
                     1.0F
                  );
            }

            if (this.tickCount == 5) {
               this.rakoth.setTargetRotation(this.targetYaw, 0.0F, 15, AbstractLargeMonster.TurnDirection.LEFT, true);
            }

            if (this.tickCount == 18) {
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(3.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.5)
                  .ignoreShield()
                  .stun(45)
                  .build();
               this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 10.0, 10.0, 10.0, attackDefinition);
               this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 6.0), 2.0F, 240);
               this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 6.0), 4.0F, 10, 20, 5);
               this.rakoth
                  .level()
                  .playSound(
                     null,
                     this.rakoth.getX(),
                     this.rakoth.getY(),
                     this.rakoth.getZ(),
                     (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
                     this.rakoth.getSoundSource(),
                     2.0F,
                     1.0F
                  );
            }

            if (this.tickCount == 30) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      FRONT,
      RIGHT,
      LEFT;
   }
}
