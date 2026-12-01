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

public class LeivekilthBellySlamGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public LeivekilthBellySlamGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.BELLY_SLAM;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.BELLY_SLAM;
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
            (SoundEvent)ModSounds.LEIVEKILTH_CHARGE.get(),
            this.leivekilth.getSoundSource(),
            1.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.BELLY_SLAM) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.leivekilth.stopTracking();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 1) {
         this.leivekilth.startTrackingEntity(this.leivekilth.getTarget(), 20, 2.5F);
      }

      if (this.tickCount >= 15 && this.tickCount < 18 && this.leivekilth.getTarget() != null && this.leivekilth.distanceToSqr(this.leivekilth.getTarget()) > 25.0) {
         Vec3 direction = this.leivekilth.getLookAngle().normalize().scale(1.0);
         this.leivekilth.setDeltaMovement(direction);
      }

      if (this.tickCount == 17) {
         this.leivekilth.spawnGroundEffects(new Vec3(0.0, 0.0, 4.0), 5.0F, 100, 20, 10);
         this.leivekilth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 4.0), 5.0F, 240);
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
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 3.0)
            .breakShield(200)
            .stun(45)
            .build();
         this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, 0.0, 4.0), 8.0, 12.0, 12.0, attackDefinition);
      }

      if (this.tickCount == 35) {
         this.isExecuting = false;
      }
   }
}
