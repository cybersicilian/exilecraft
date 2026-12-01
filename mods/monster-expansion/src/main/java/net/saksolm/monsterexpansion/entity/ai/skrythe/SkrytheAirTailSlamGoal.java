package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class SkrytheAirTailSlamGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private Vec3 direction = Vec3.ZERO;
   private boolean isExecuting = false;

   public SkrytheAirTailSlamGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_TAIL_SLAM;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_TAIL_SLAM;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.getNavigation().stop();
      this.skrythe.setRotationManual(true);
      this.skrythe
         .level()
         .playSound(
            null,
            this.skrythe.getX(),
            this.skrythe.getY(),
            this.skrythe.getZ(),
            (SoundEvent)ModSounds.SKRYTHE_TAIL_SLAM.get(),
            this.skrythe.getSoundSource(),
            1.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.skrythe.getNavigation().stop();
      this.skrythe.disableFly();
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_TAIL_SLAM) {
         this.skrythe.setRotationManual(false);
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.skrythe.getTarget() != null && this.skrythe.distanceToSqr(this.skrythe.getTarget()) < 25.0 && this.tickCount < 16) {
         Vec3 retreatVector = this.skrythe.getLookAngle().scale(-0.35);
         this.skrythe.setDeltaMovement(retreatVector);
      }

      if (this.tickCount < 5) {
         this.skrythe.setTargetRotation(this.skrythe.getPredictedAngle(1), 0.0F, 5);
      }

      if (this.tickCount > 10 && this.tickCount <= 25 && !this.skrythe.onGround()) {
         this.skrythe.setDeltaMovement(new Vec3(0.0, -2.0, 0.0));
      }

      if (this.tickCount == 16) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(3.0F)
            .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 3.0)
            .ignoreShield()
            .stun(55)
            .build();
         if (!this.skrythe.isTailCut()) {
            this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 8.0), 6.0, 12.0, 16.0, attackDefinition);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 3.0), 1.0F, 240);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 6.0), 1.0F, 240);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 9.0), 3.0F, 240);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, 3.0), 3.0F, 10, 10, 1);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, 6.0), 3.0F, 10, 10, 1);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, 9.0), 3.0F, 10, 10, 1);
         } else {
            this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 4.0), 6.0, 12.0, 8.0, attackDefinition);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 3.0), 1.0F, 240);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 5.0), 1.0F, 240);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, 3.0), 3.0F, 10, 10, 1);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, 5.0), 3.0F, 10, 10, 1);
         }

         this.skrythe.disableFly();
         this.skrythe
            .level()
            .playSound(
               null,
               this.skrythe.getX(),
               this.skrythe.getY(),
               this.skrythe.getZ(),
               (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
               this.skrythe.getSoundSource(),
               2.0F,
               1.0F
            );
      }

      if (this.tickCount == 25) {
         this.skrythe.setDeltaMovement(new Vec3(0.0, 0.5, 0.0));
      }

      if (this.tickCount == 27) {
         this.skrythe.setDeltaMovement(new Vec3(0.0, -0.5, 0.0));
      }

      if (this.tickCount >= 41) {
         this.isExecuting = false;
      }
   }
}
