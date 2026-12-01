package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RhyzaLeapGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private Vec3 direction = Vec3.ZERO;

   public RhyzaLeapGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.LEAP;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.LEAP;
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
            null, this.rhyza.getX(), this.rhyza.getY(), this.rhyza.getZ(), (SoundEvent)ModSounds.RHYZA_LEAP.get(), this.rhyza.getSoundSource(), 2.0F, 1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.LEAP) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
      }

      this.rhyza.setRotationManual(false);
      this.rhyza.resetPartOffsets();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount > 1 && this.tickCount <= 6) {
         this.rhyza.setTargetRotation(this.rhyza.getPredictedAngle(5), 0.0F, 5);
         Vec3 retreatVector = this.rhyza.getLookAngle().scale(-0.35);
         this.rhyza.setDeltaMovement(retreatVector);
         this.rhyza.addPartOffset(this.rhyza.getHeadPart(), new Vec3(-0.4, -0.1, -0.2));
      }

      if (this.tickCount == 6) {
         this.direction = this.rhyza.getPredictedHorizontalDirection(5);
      }

      if (this.tickCount >= 7 && this.tickCount <= 10) {
         this.rhyza.setDeltaMovement(this.direction.scale(2.0));
         this.rhyza.resetPartOffsets();
      }

      if (this.tickCount == 10) {
         this.rhyza.setTargetRotation(this.rhyza.yBodyRot + 180.0F, 0.0F, 20, AbstractLargeMonster.TurnDirection.LEFT, true);
      }

      if (this.tickCount > 10 && this.tickCount <= 25) {
         double slideSpeed = Mth.lerp((double)((float)(this.tickCount - 10) / 14.0F), 2.0, 0.0);
         this.rhyza.setDeltaMovement(this.direction.scale(slideSpeed));
      }

      if (this.tickCount == 14) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(3.0F)
            .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
            .breakShield(200)
            .stun(40)
            .build();
         this.rhyza.dealDamageInOrientedBox(this.rhyza.position(), Vec3.ZERO, 8.0, 8.0, 8.0, attackDefinition);
         this.rhyza.spawnSmashedGroundEffect(Vec3.ZERO, 2.0F, 240);
         this.rhyza.spawnGroundEffects(Vec3.ZERO, 4.0F, 10, 20, 5);
         this.rhyza
            .level()
            .playSound(
               null,
               this.rhyza.getX(),
               this.rhyza.getY(),
               this.rhyza.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(),
               this.rhyza.getSoundSource(),
               2.0F,
               1.0F
            );
         this.rhyza
            .level()
            .playSound(
               null,
               this.rhyza.getX(),
               this.rhyza.getY(),
               this.rhyza.getZ(),
               (SoundEvent)ModSounds.RHYZA_DRAG.get(),
               this.rhyza.getSoundSource(),
               1.0F,
               1.0F
            );
      }

      if (this.tickCount == 30) {
         this.isExecuting = false;
      }
   }
}
