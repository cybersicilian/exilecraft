package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class LeivekilthRightSlamGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public LeivekilthRightSlamGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.RIGHT_SLAM;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.RIGHT_SLAM;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.getNavigation().stop();
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.leivekilth.setRotationManual(true);
      this.leivekilth
         .level()
         .playSound(
            null,
            this.leivekilth.getX(),
            this.leivekilth.getY(),
            this.leivekilth.getZ(),
            (SoundEvent)ModSounds.LEIVEKILTH_GROWL.get(),
            this.leivekilth.getSoundSource(),
            1.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.RIGHT_SLAM) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 1) {
         this.leivekilth.setTargetRotation(this.leivekilth.getPredictedAngle(10), 0.0F, 10);
      }

      if (this.tickCount > 8 && this.tickCount < 12) {
         Vec3 retreatVector = this.leivekilth.getLookAngle().normalize().scale(0.9F);
         this.leivekilth.setDeltaMovement(retreatVector);
      }

      if (this.tickCount > 18 && this.tickCount < 22) {
         Vec3 retreatVector = this.leivekilth.getLookAngle().normalize().scale(0.9F);
         this.leivekilth.setDeltaMovement(retreatVector);
      }

      if (this.tickCount == 13) {
         this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, 4.0), 2.0F, 10, 10, 5);
         this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 5.0), 2.0F, 240);
         this.leivekilth
            .level()
            .playSound(
               null,
               this.leivekilth.getX(),
               this.leivekilth.getY(),
               this.leivekilth.getZ(),
               (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
               this.leivekilth.getSoundSource(),
               2.0F,
               1.0F
            );
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.25)
            .breakShield(100)
            .stun(35)
            .build();
         this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 4.0), 8.0, 8.0, 8.0, attackDefinition);
      }

      if (this.tickCount == 23) {
         this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, 4.0), 2.0F, 10, 10, 5);
         this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 4.0), 2.0F, 240);
         this.leivekilth
            .level()
            .playSound(
               null,
               this.leivekilth.getX(),
               this.leivekilth.getY(),
               this.leivekilth.getZ(),
               (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
               this.leivekilth.getSoundSource(),
               2.0F,
               1.0F
            );
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.25)
            .breakShield(100)
            .stun(35)
            .build();
         this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 4.0), 8.0, 8.0, 8.0, attackDefinition);
      }

      if (this.tickCount == 35) {
         this.isExecuting = false;
      }
   }
}
