package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RhyzaFrenzyGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private boolean firstSlash = false;
   private RhyzaFrenzyGoal.Phase currentPhase;
   private float againChance = 0.9F;

   public RhyzaFrenzyGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.FRENZY;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.FRENZY;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
      this.rhyza.resetPartOffsets();
      this.againChance = 0.9F;
      this.currentPhase = RhyzaFrenzyGoal.Phase.START;
      this.rhyza.setFrenzyState(RhyzaEntity.FrenzyState.START.ordinal());
      this.rhyza
         .level()
         .playSound(
            null,
            this.rhyza.getX(),
            this.rhyza.getY(),
            this.rhyza.getZ(),
            (SoundEvent)ModSounds.RHYZA_SLASH.get(),
            this.rhyza.getSoundSource(),
            1.0F,
            1.0F
         );
      this.rhyza.startTrackingEntity(this.rhyza.getTarget(), 20, 2.0F);
      this.firstSlash = true;
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.FRENZY) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
      }

      this.rhyza.setRotationManual(false);
      this.rhyza.resetPartOffsets();
      this.rhyza.setFrenzyState(RhyzaEntity.FrenzyState.NONE.ordinal());
      this.currentPhase = null;
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case START:
            if (this.tickCount > 5) {
               this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().normalize().scale(0.5));
            }

            if (this.tickCount > 6) {
               this.tickCount = 0;
               this.rhyza.setFrenzyState(RhyzaEntity.FrenzyState.LEFT.ordinal());
               this.currentPhase = RhyzaFrenzyGoal.Phase.LEFT;
            }
            break;
         case LEFT:
            if (this.tickCount <= 2) {
               this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().normalize().scale(0.5));
            }

            if (this.tickCount == 2 && !this.firstSlash) {
               this.rhyza
                  .level()
                  .playSound(
                     null,
                     this.rhyza.getX(),
                     this.rhyza.getY(),
                     this.rhyza.getZ(),
                     (SoundEvent)ModSounds.RHYZA_CLAW.get(),
                     this.rhyza.getSoundSource(),
                     1.0F,
                     1.0F
                  );
            }

            if (this.tickCount == 3) {
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(1.5F)
                  .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
                  .breakShield(100)
                  .stun(25)
                  .addEffect(new MobEffectInstance((MobEffect)ModEffects.BLEEDING.get(), 200), 0.2F)
                  .build();
               this.rhyza.dealDamageInOrientedBox(this.rhyza.position(), new Vec3(0.0, 0.0, 2.0), 6.0, 10.0, 5.0, attackDefinition);
            }

            if (this.tickCount > 5) {
               if (this.rhyza.getRandom().nextDouble() < (double)this.againChance
                  && this.rhyza.isTargetInOrientedBox(this.rhyza.getTarget(), new Vec3(0.0, 0.0, 3.0), 4.0, 9.0, 5.0)) {
                  this.againChance -= 0.1F;
                  this.currentPhase = RhyzaFrenzyGoal.Phase.LEFT_TO_RIGHT;
                  this.rhyza.setFrenzyState(RhyzaEntity.FrenzyState.LEFT_TO_RIGHT.ordinal());
               } else {
                  this.currentPhase = RhyzaFrenzyGoal.Phase.LEFT_FINISH;
                  this.rhyza.setFrenzyState(RhyzaEntity.FrenzyState.LEFT_FINISH.ordinal());
               }

               this.tickCount = 0;
               this.firstSlash = false;
            }
            break;
         case LEFT_TO_RIGHT:
            if (this.tickCount == 1) {
               this.rhyza.startTrackingEntity(this.rhyza.getTarget(), 20, 2.0F);
            }

            if (this.tickCount > 4) {
               this.currentPhase = RhyzaFrenzyGoal.Phase.RIGHT;
               this.tickCount = 0;
               this.rhyza.setFrenzyState(RhyzaEntity.FrenzyState.RIGHT.ordinal());
            }
            break;
         case RIGHT:
            if (this.tickCount <= 2) {
               this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().normalize().scale(0.5));
            }

            if (this.tickCount == 2) {
               this.rhyza
                  .level()
                  .playSound(
                     null,
                     this.rhyza.getX(),
                     this.rhyza.getY(),
                     this.rhyza.getZ(),
                     (SoundEvent)ModSounds.RHYZA_CLAW.get(),
                     this.rhyza.getSoundSource(),
                     1.0F,
                     1.0F
                  );
            }

            if (this.tickCount == 3) {
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(1.5F)
                  .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
                  .breakShield(100)
                  .stun(25)
                  .addEffect(new MobEffectInstance((MobEffect)ModEffects.BLEEDING.get(), 200), 0.2F)
                  .build();
               this.rhyza.dealDamageInOrientedBox(this.rhyza.position(), new Vec3(0.0, 0.0, 2.0), 6.0, 8.0, 5.0, attackDefinition);
            }

            if (this.tickCount > 5) {
               if (this.rhyza.getRandom().nextDouble() < (double)this.againChance
                  && this.rhyza.isTargetInOrientedBox(this.rhyza.getTarget(), new Vec3(0.0, 0.0, 3.0), 4.0, 9.0, 5.0)) {
                  this.againChance -= 0.1F;
                  this.currentPhase = RhyzaFrenzyGoal.Phase.RIGHT_TO_LEFT;
                  this.rhyza.setFrenzyState(RhyzaEntity.FrenzyState.RIGHT_TO_LEFT.ordinal());
               } else {
                  this.currentPhase = RhyzaFrenzyGoal.Phase.RIGHT_FINISH;
                  this.rhyza.setFrenzyState(RhyzaEntity.FrenzyState.RIGHT_FINISH.ordinal());
               }

               this.tickCount = 0;
            }
            break;
         case RIGHT_TO_LEFT:
            if (this.tickCount == 1) {
               this.rhyza.startTrackingEntity(this.rhyza.getTarget(), 20, 2.0F);
            }

            if (this.tickCount > 4) {
               this.currentPhase = RhyzaFrenzyGoal.Phase.LEFT;
               this.tickCount = 0;
               this.rhyza.setFrenzyState(RhyzaEntity.FrenzyState.LEFT.ordinal());
            }
            break;
         case LEFT_FINISH:
            if (this.tickCount == 1) {
               this.rhyza
                  .level()
                  .playSound(
                     null,
                     this.rhyza.getX(),
                     this.rhyza.getY(),
                     this.rhyza.getZ(),
                     (SoundEvent)ModSounds.RHYZA_CLAW_UNSTUCK.get(),
                     this.rhyza.getSoundSource(),
                     1.0F,
                     1.0F
                  );
            }

            if (this.tickCount < 3) {
               Vec3 retreatVector = this.rhyza.getLookAngle().scale(-0.2);
               this.rhyza.setDeltaMovement(retreatVector);
            }

            if (this.tickCount > 10) {
               this.currentPhase = null;
               this.isExecuting = false;
            }
            break;
         case RIGHT_FINISH:
            if (this.tickCount == 1) {
               this.rhyza
                  .level()
                  .playSound(
                     null,
                     this.rhyza.getX(),
                     this.rhyza.getY(),
                     this.rhyza.getZ(),
                     (SoundEvent)ModSounds.RHYZA_CLAW_UNSTUCK.get(),
                     this.rhyza.getSoundSource(),
                     1.0F,
                     1.0F
                  );
            }

            if (this.tickCount < 3) {
               Vec3 retreatVector = this.rhyza.getLookAngle().scale(-0.2);
               this.rhyza.setDeltaMovement(retreatVector);
            }

            if (this.tickCount > 10) {
               this.currentPhase = null;
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      START,
      LEFT,
      LEFT_TO_RIGHT,
      RIGHT,
      RIGHT_TO_LEFT,
      LEFT_FINISH,
      RIGHT_FINISH;
   }
}
