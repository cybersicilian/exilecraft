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

public class LeivekilthHeadStabGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public LeivekilthHeadStabGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.HEAD_STAB;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.HEAD_STAB;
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
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.HEAD_STAB) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.leivekilth.stopTracking();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount >= 1 && this.tickCount < 13) {
         this.leivekilth.startTrackingEntity(this.leivekilth.getTarget(), 20, 0.25F);
         Vec3 retreatVector = this.leivekilth.getLookAngle().normalize().scale(0.5);
         this.leivekilth.setDeltaMovement(retreatVector);
      }

      if (this.tickCount == 15) {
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
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 1.0)
            .breakShield(200)
            .stun(45)
            .build();
         this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 4.0), 8.0, 8.0, 8.0, attackDefinition);
      }

      if (this.tickCount == 30) {
         this.isExecuting = false;
      }
   }
}
