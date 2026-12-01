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

public class RhyzaSlashGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RhyzaSlashGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.SLASH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.SLASH;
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
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.SLASH) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
      }

      this.rhyza.setRotationManual(false);
      this.rhyza.resetPartOffsets();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount >= 6 && this.tickCount <= 10) {
         this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().normalize().scale(0.5));
      }

      if (this.tickCount >= 10 && this.tickCount <= 12) {
         this.rhyza.setDeltaMovement(Vec3.ZERO);
      }

      if (this.tickCount == 10) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(1.5F)
            .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
            .breakShield(100)
            .stun(25)
            .addEffect(new MobEffectInstance((MobEffect)ModEffects.BLEEDING.get(), 200), 0.2F)
            .build();
         this.rhyza.dealDamageInOrientedBox(this.rhyza.position(), new Vec3(0.0, 0.0, 2.0), 6.0, 10.0, 5.0, attackDefinition);
      }

      if (this.tickCount == 14) {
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

      if (this.tickCount >= 12 && this.tickCount <= 15) {
         this.rhyza.addPartOffset(this.rhyza.getHeadPart(), new Vec3(-0.5, 0.05, 0.2));
         Vec3 retreatVector = this.rhyza.getLookAngle().scale(-0.2);
         this.rhyza.setDeltaMovement(retreatVector);
      }

      if (this.tickCount == 22) {
         this.isExecuting = false;
      }
   }
}
