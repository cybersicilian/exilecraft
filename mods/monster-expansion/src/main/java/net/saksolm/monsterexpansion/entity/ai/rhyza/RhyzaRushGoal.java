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

public class RhyzaRushGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private Vec3 direction;

   public RhyzaRushGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.RUSH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.RUSH;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
      this.rhyza.resetPartOffsets();
      this.rhyza
         .level()
         .playSound(
            null, this.rhyza.getX(), this.rhyza.getY(), this.rhyza.getZ(), (SoundEvent)ModSounds.RHYZA_RUSH.get(), this.rhyza.getSoundSource(), 2.0F, 1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.RUSH) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
      }

      this.rhyza.setRotationManual(false);
      this.rhyza.resetPartOffsets();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount >= 1 && this.tickCount <= 10) {
         this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().scale(-0.3));
      }

      if (this.tickCount == 5) {
         this.rhyza.setTargetRotation(this.rhyza.getPredictedAngle(5), 0.0F, 10, AbstractLargeMonster.TurnDirection.SHORTEST, true);
      }

      if (this.tickCount == 9) {
         this.direction = this.rhyza.getPredictedHorizontalDirection(5);
      }

      if (this.tickCount >= 10 && this.tickCount <= 12) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 2.0)
            .ignoreShield()
            .stun(35)
            .addEffect(new MobEffectInstance((MobEffect)ModEffects.BLEEDING.get(), 200), 0.5F)
            .build();
         this.rhyza.dealDamageInOrientedBox(this.rhyza.position(), new Vec3(0.0, 0.0, 3.0), 2.0, 6.0, 6.0, attackDefinition);
         this.rhyza.setTargetRotation(this.rhyza.getYawFromDirection(this.direction), 0.0F, 10, AbstractLargeMonster.TurnDirection.SHORTEST, true);
         this.rhyza.setDeltaMovement(this.direction.scale(3.0));
         this.rhyza.setPartOffset(this.rhyza.getHeadPart(), new Vec3(0.0, -1.0, 0.15));
      }

      if (this.tickCount == 16) {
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
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
            .breakShield(100)
            .stun(35)
            .addEffect(new MobEffectInstance((MobEffect)ModEffects.BLEEDING.get(), 200), 0.2F)
            .build();
         this.rhyza.dealDamageInOrientedBox(this.rhyza.position(), new Vec3(0.0, 0.0, 2.0), 8.0, 6.0, 6.0, attackDefinition);
         this.rhyza.setPartOffset(this.rhyza.getHeadPart(), new Vec3(0.0, 0.0, -0.35));
      }

      if (this.tickCount == 24) {
         this.rhyza.resetPartOffsets();
      }

      if (this.tickCount == 30) {
         this.isExecuting = false;
      }
   }
}
