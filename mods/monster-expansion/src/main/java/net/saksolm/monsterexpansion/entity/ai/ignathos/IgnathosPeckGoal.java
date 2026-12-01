package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class IgnathosPeckGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private IgnathosPeckGoal.Phase currentPhase;
   private static final double FAR_DISTANCE_THRESHOLD_SQ = 49.0;

   public IgnathosPeckGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.PECK;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.PECK;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      if (this.ignathos.getTarget() == null) {
         this.stop();
      } else {
         boolean isFar = this.ignathos.distanceToSqr(this.ignathos.getTarget()) > 49.0;
         if (isFar) {
            this.currentPhase = IgnathosPeckGoal.Phase.PECK_LEAP;
            this.ignathos.setPeckState(IgnathosEntity.PeckState.LEAP.ordinal());
         } else {
            this.currentPhase = IgnathosPeckGoal.Phase.PECK_STILL;
            this.ignathos.setPeckState(IgnathosEntity.PeckState.STILL.ordinal());
         }
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.currentPhase = null;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.PECK) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setPeckState(IgnathosEntity.PeckState.NONE.ordinal());
      this.ignathos.setRotationManual(false);
   }

   private void transitionAfterPeck() {
      this.tickCount = 0;
      if (!this.ignathos.isEnraged()) {
         this.currentPhase = IgnathosPeckGoal.Phase.END;
         this.ignathos.setPeckState(IgnathosEntity.PeckState.END.ordinal());
      } else if (this.ignathos.getRandom().nextBoolean()) {
         this.currentPhase = IgnathosPeckGoal.Phase.BIG_PECK;
         this.ignathos.setPeckState(IgnathosEntity.PeckState.BIG.ordinal());
      } else {
         this.currentPhase = IgnathosPeckGoal.Phase.END;
         this.ignathos.setPeckState(IgnathosEntity.PeckState.END.ordinal());
      }
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case PECK_STILL:
            if (this.tickCount == 1) {
               this.ignathos.startTrackingEntity(this.ignathos.getTarget(), 10, 5.0F);
               if (this.tickCount == 1) {
                  this.ignathos
                     .level()
                     .playSound(
                        null,
                        this.ignathos.getX(),
                        this.ignathos.getY(),
                        this.ignathos.getZ(),
                        (SoundEvent)ModSounds.IGNATHOS_SOUND3.get(),
                        this.ignathos.getSoundSource(),
                        3.0F,
                        1.0F
                     );
               }
            }

            if (this.tickCount >= 5 && this.tickCount <= 13) {
               Vec3 leapDirection = this.ignathos.getLookAngle().normalize().scale(0.35F);
               this.ignathos.setScaledHorizontalDeltaMovement(leapDirection);
            }

            if (this.tickCount == 13) {
               this.ignathos.setDeltaMovement(Vec3.ZERO);
            }

            if (this.tickCount == 7 || this.tickCount == 10 || this.tickCount == 15 || this.tickCount == 19) {
               AttackDefinition attackDefinition = null;
               if (!this.ignathos.hasFuel()) {
                  attackDefinition = new AttackDefinition.Builder()
                     .damage(2.0F)
                     .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
                     .breakShield(100)
                     .stun(35)
                     .build();
               } else {
                  attackDefinition = new AttackDefinition.Builder()
                     .damage(2.0F)
                     .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
                     .withElement(DamageTypes.ElementType.FIRE)
                     .addEffect(new MobEffectInstance((MobEffect)ModEffects.FLAREVEIN.get(), 400, 0, false, false, true), 0.5F)
                     .breakShield(100)
                     .stun(35)
                     .build();
               }

               this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(0.0, 0.0, 2.3F), 4.0, 6.0, 4.0, attackDefinition);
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
                     1.1F
                  );
               this.ignathos.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 2.3F), 1.0F, 100);
               this.ignathos.spawnGroundEffects(new Vec3(0.0, 0.0, 2.3F), 1.0F, 5, 2, 0);
            }

            if (this.tickCount >= 20) {
               this.transitionAfterPeck();
            }
            break;
         case PECK_LEAP:
            if (this.tickCount == 1) {
               this.ignathos.startTrackingEntity(this.ignathos.getTarget(), 10, 5.0F);
               if (this.tickCount == 1) {
                  this.ignathos
                     .level()
                     .playSound(
                        null,
                        this.ignathos.getX(),
                        this.ignathos.getY(),
                        this.ignathos.getZ(),
                        (SoundEvent)ModSounds.IGNATHOS_SOUND3.get(),
                        this.ignathos.getSoundSource(),
                        3.0F,
                        1.0F
                     );
               }
            }

            if (this.tickCount >= 2 && this.tickCount <= 6) {
               Vec3 leapDirection = this.ignathos.getLookAngle().normalize().scale(0.75);
               this.ignathos.setScaledHorizontalDeltaMovement(leapDirection);
            }

            if (this.tickCount >= 8 && this.tickCount <= 16) {
               Vec3 leapDirection = this.ignathos.getLookAngle().normalize().scale(0.35F);
               this.ignathos.setScaledHorizontalDeltaMovement(leapDirection);
            }

            if (this.tickCount == 16) {
               this.ignathos.setDeltaMovement(Vec3.ZERO);
            }

            if (this.tickCount == 10 || this.tickCount == 13 || this.tickCount == 18 || this.tickCount == 22) {
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(2.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
                  .breakShield(100)
                  .stun(35)
                  .build();
               this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(0.0, 0.0, 2.3F), 4.0, 6.0, 4.0, attackDefinition);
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
                     1.1F
                  );
               this.ignathos.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 2.3F), 1.0F, 100);
               this.ignathos.spawnGroundEffects(new Vec3(0.0, 0.0, 2.3F), 1.0F, 5, 2, 0);
            }

            if (this.tickCount >= 23) {
               this.transitionAfterPeck();
            }
            break;
         case BIG_PECK:
            if (this.tickCount == 10) {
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
                     1.1F
                  );
               this.ignathos.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 2.3F), 1.0F, 100);
               this.ignathos.spawnGroundEffects(new Vec3(0.0, 0.0, 2.3F), 1.0F, 5, 2, 0);
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(3.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
                  .breakShield(100)
                  .stun(45)
                  .build();
               this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(0.0, 0.0, 2.3F), 6.0, 6.0, 6.0, attackDefinition);
            }

            if (this.tickCount >= 15) {
               this.tickCount = 0;
               this.currentPhase = IgnathosPeckGoal.Phase.END;
               this.ignathos.setPeckState(IgnathosEntity.PeckState.END.ordinal());
            }
            break;
         case END:
            if (this.tickCount >= 16) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      PECK_STILL,
      PECK_LEAP,
      BIG_PECK,
      END;
   }
}
