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

public class SkrytheAirClawGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private Vec3 direction = Vec3.ZERO;
   private boolean isExecuting = false;

   public SkrytheAirClawGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_CLAW;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_CLAW;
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
            (SoundEvent)ModSounds.SKRYTHE_AIR_CLAW.get(),
            this.skrythe.getSoundSource(),
            2.2F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.skrythe.getNavigation().stop();
      this.skrythe.setRotationManual(false);
      this.skrythe.setDeltaMovement(new Vec3(0.0, 0.1, 0.0));
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_CLAW) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount < 10) {
         this.skrythe.setTargetRotation(this.skrythe.getPredictedAngle(1), 0.0F, 5);
         Vec3 retreatVector = this.skrythe.getLookAngle().scale(-0.5).add(new Vec3(0.0, 0.25, 0.0));
         this.skrythe.setDeltaMovement(retreatVector);
      }

      if (this.tickCount == 10) {
         if (this.skrythe.getTarget() != null) {
            this.direction = this.skrythe.getTarget().position().subtract(this.skrythe.position()).normalize().scale(1.35F);
         } else {
            this.direction = Vec3.ZERO;
         }
      }

      if (this.tickCount >= 12 && this.tickCount < 27) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 5.0)
            .ignoreShield()
            .stun(35)
            .build();
         this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 0.0), 8.0, 10.0, 10.0, attackDefinition);
         this.skrythe.setDeltaMovement(this.direction.x, this.direction.y, this.direction.z);
      }

      if (this.tickCount >= 30) {
         this.isExecuting = false;
      }
   }
}
