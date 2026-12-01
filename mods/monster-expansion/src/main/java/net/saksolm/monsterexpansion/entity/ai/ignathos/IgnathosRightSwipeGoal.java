package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class IgnathosRightSwipeGoal extends Goal {
   private IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public IgnathosRightSwipeGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.RIGHT_SWIPE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.RIGHT_SWIPE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.ignathos.startTrackingEntity(this.ignathos.getTarget(), 10, 2.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.RIGHT_SWIPE) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount < 5) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(-0.2F));
      }

      if (this.tickCount >= 5 && this.tickCount < 7) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(1.0));
      }

      if (this.tickCount >= 7 && this.tickCount <= 15) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(0.0));
      }

      if (this.tickCount >= 7 && this.tickCount <= 8) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
            .breakShield(100)
            .stun(35)
            .build();
         this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(0.0, 0.0, 4.0), 8.0, 10.0, 4.0, attackDefinition);
      }

      if (this.tickCount >= 11 && this.tickCount <= 12) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
            .breakShield(100)
            .stun(35)
            .build();
         this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(0.0, 0.0, 4.0), 8.0, 10.0, 4.0, attackDefinition);
      }

      if (this.tickCount == 17) {
         this.isExecuting = false;
      }
   }
}
