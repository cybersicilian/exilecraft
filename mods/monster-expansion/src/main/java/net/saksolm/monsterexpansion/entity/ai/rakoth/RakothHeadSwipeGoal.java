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

public class RakothHeadSwipeGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RakothHeadSwipeGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rakoth.getTarget() != null && this.rakoth.getCurrentAbility() == RakothEntity.Ability.HEAD_SWIPE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentAbility() == RakothEntity.Ability.HEAD_SWIPE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.getNavigation().stop();
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.rakoth.setRotationManual(true);
      this.rakoth.startTrackingEntity(this.rakoth.getTarget(), 20, 5.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      if (this.rakoth.getCurrentAbility() == RakothEntity.Ability.HEAD_SWIPE) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }

      this.rakoth.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (!this.rakoth.isAbilityEnraged()) {
         if (this.tickCount == 8) {
            this.rakoth
               .level()
               .playSound(
                  null,
                  this.rakoth.getX(),
                  this.rakoth.getY(),
                  this.rakoth.getZ(),
                  (SoundEvent)ModSounds.GENERIC_SHORT_DRAG.get(),
                  this.rakoth.getSoundSource(),
                  2.0F,
                  1.0F
               );
         }

         if (this.tickCount >= 7 && this.tickCount <= 14) {
            this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
               .breakShield(100)
               .stun(35)
               .build();
            this.rakoth.dealDamageInOrientedBox(this.rakoth.getHeadPos(), Vec3.ZERO, 5.0, 5.0, 5.0, attackDefinition);
            this.rakoth.spawnGroundEffects(this.rakoth.getHeadPos(), Vec3.ZERO, 2.0F, 2, 2, 0, 1.0F, 1.0F);
         }

         if (this.tickCount == 14) {
            this.rakoth.spawnGroundEffects(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 2.0F, 20, 5, 1, new Vec3(1.0, 0.0, 0.0), 1.0F, 1.0F);
         }

         if (this.tickCount == 22) {
            this.rakoth
               .level()
               .playSound(
                  null,
                  this.rakoth.getX(),
                  this.rakoth.getY(),
                  this.rakoth.getZ(),
                  (SoundEvent)ModSounds.GENERIC_SHORT_DRAG.get(),
                  this.rakoth.getSoundSource(),
                  2.0F,
                  0.85F
               );
         }

         if (this.tickCount >= 22 && this.tickCount <= 25) {
            this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
               .breakShield(100)
               .stun(35)
               .build();
            this.rakoth.dealDamageInOrientedBox(this.rakoth.getHeadPos(), Vec3.ZERO, 5.0, 5.0, 5.0, attackDefinition);
            this.rakoth.spawnGroundEffects(this.rakoth.getHeadPos(), Vec3.ZERO, 2.0F, 2, 2, 0, 1.0F, 1.0F);
         }

         if (this.tickCount == 25) {
            this.rakoth.spawnGroundEffects(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 2.0F, 20, 5, 1, new Vec3(-1.0, 0.0, 0.0), 1.0F, 1.0F);
         }

         if (this.tickCount >= 27 && this.tickCount <= 33) {
            this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.3F));
         }

         if (this.tickCount == 40) {
            this.isExecuting = false;
         }
      } else {
         if (this.tickCount == 8) {
            this.rakoth
               .level()
               .playSound(
                  null,
                  this.rakoth.getX(),
                  this.rakoth.getY(),
                  this.rakoth.getZ(),
                  (SoundEvent)ModSounds.GENERIC_SHORT_DRAG.get(),
                  this.rakoth.getSoundSource(),
                  2.0F,
                  1.0F
               );
         }

         if (this.tickCount >= 7 && this.tickCount <= 14) {
            this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
               .breakShield(100)
               .stun(35)
               .build();
            this.rakoth.dealDamageInOrientedBox(this.rakoth.getHeadPos(), Vec3.ZERO, 5.0, 5.0, 5.0, attackDefinition);
            this.rakoth.spawnGroundEffects(this.rakoth.getHeadPos(), Vec3.ZERO, 2.0F, 2, 2, 0, 1.0F, 1.0F);
         }

         if (this.tickCount == 14) {
            this.rakoth.spawnGroundEffects(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 2.0F, 20, 5, 1, new Vec3(1.0, 0.0, 0.0), 1.0F, 1.0F);
         }

         if (this.tickCount == 22) {
            this.rakoth
               .level()
               .playSound(
                  null,
                  this.rakoth.getX(),
                  this.rakoth.getY(),
                  this.rakoth.getZ(),
                  (SoundEvent)ModSounds.GENERIC_SHORT_DRAG.get(),
                  this.rakoth.getSoundSource(),
                  2.0F,
                  0.85F
               );
         }

         if (this.tickCount >= 22 && this.tickCount <= 25) {
            this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
               .breakShield(100)
               .stun(35)
               .build();
            this.rakoth.dealDamageInOrientedBox(this.rakoth.getHeadPos(), Vec3.ZERO, 5.0, 5.0, 5.0, attackDefinition);
            this.rakoth.spawnGroundEffects(this.rakoth.getHeadPos(), Vec3.ZERO, 2.0F, 2, 2, 0, 1.0F, 1.0F);
         }

         if (this.tickCount == 25) {
            this.rakoth.spawnGroundEffects(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 2.0F, 20, 5, 1, new Vec3(-1.0, 0.0, 0.0), 1.0F, 1.0F);
         }

         if (this.tickCount == 30) {
            this.rakoth
               .level()
               .playSound(
                  null,
                  this.rakoth.getX(),
                  this.rakoth.getY(),
                  this.rakoth.getZ(),
                  (SoundEvent)ModSounds.GENERIC_SHORT_DRAG.get(),
                  this.rakoth.getSoundSource(),
                  2.0F,
                  1.0F
               );
         }

         if (this.tickCount >= 30 && this.tickCount <= 34) {
            this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
               .breakShield(100)
               .stun(35)
               .build();
            this.rakoth.dealDamageInOrientedBox(this.rakoth.getHeadPos(), Vec3.ZERO, 5.0, 5.0, 5.0, attackDefinition);
            this.rakoth.spawnGroundEffects(this.rakoth.getHeadPos(), Vec3.ZERO, 2.0F, 2, 2, 0, 1.0F, 1.0F);
         }

         if (this.tickCount == 34) {
            this.rakoth.spawnGroundEffects(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 2.0F, 20, 5, 1, new Vec3(1.0, 0.0, 0.0), 1.0F, 1.0F);
         }

         if (this.tickCount == 42) {
            this.rakoth
               .level()
               .playSound(
                  null,
                  this.rakoth.getX(),
                  this.rakoth.getY(),
                  this.rakoth.getZ(),
                  (SoundEvent)ModSounds.GENERIC_SHORT_DRAG.get(),
                  this.rakoth.getSoundSource(),
                  2.0F,
                  1.1F
               );
         }

         if (this.tickCount >= 42 && this.tickCount <= 49) {
            this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
               .breakShield(100)
               .stun(35)
               .build();
            this.rakoth.dealDamageInOrientedBox(this.rakoth.getHeadPos(), Vec3.ZERO, 5.0, 5.0, 5.0, attackDefinition);
            this.rakoth.spawnGroundEffects(this.rakoth.getHeadPos(), Vec3.ZERO, 2.0F, 2, 2, 0, 1.0F, 1.0F);
         }

         if (this.tickCount == 49) {
            this.rakoth.spawnGroundEffects(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 2.0F, 20, 5, 1, new Vec3(-1.0, 0.0, 0.0), 1.0F, 1.0F);
         }

         if (this.tickCount >= 51 && this.tickCount <= 54) {
            this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.3F));
         }

         if (this.tickCount == 62) {
            this.isExecuting = false;
         }
      }
   }
}
