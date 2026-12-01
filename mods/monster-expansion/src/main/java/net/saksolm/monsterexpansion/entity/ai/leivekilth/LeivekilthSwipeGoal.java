package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class LeivekilthSwipeGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private boolean right;
   private float targetYaw;

   public LeivekilthSwipeGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.SWIPE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.SWIPE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.getNavigation().stop();
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.leivekilth.setRotationManual(true);
      this.targetYaw = this.leivekilth.getPredictedAngle(5, this.leivekilth.getTarget());
      if (this.leivekilth.isTargetOnLeft(this.leivekilth.getTarget())) {
         this.leivekilth.setSwipeState(LeivekilthEntity.SwipeState.LEFT.ordinal());
         this.right = false;
      } else {
         this.leivekilth.setSwipeState(LeivekilthEntity.SwipeState.RIGHT.ordinal());
         this.right = true;
      }

      this.leivekilth.clearActiveDamageParts();
      this.leivekilth.clearHitEntities();
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.SWIPE) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.leivekilth.setSwipeState(LeivekilthEntity.SwipeState.NONE.ordinal());
      this.right = false;
      this.leivekilth.clearActiveDamageParts();
      this.leivekilth.clearHitEntities();
   }

   public void tick() {
      this.tickCount++;
      if (this.right) {
         if (this.tickCount == 8) {
            this.leivekilth.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.RIGHT, true);
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 0.25)
               .breakShield(100)
               .stun(35)
               .build();
            this.leivekilth.setActivePartAttack(attackDefinition);
            this.leivekilth.addActiveDamagePart(this.leivekilth.right_forearm);
         }

         if (this.tickCount > 8 && this.tickCount < 17) {
            this.leivekilth.spawnGroundEffects(this.leivekilth.right_forearm.position(), new Vec3(0.0, 0.0, 0.0), 2.0F, 10, 1, 0);
         }
      } else {
         if (this.tickCount == 8) {
            this.leivekilth.setTargetRotation(this.targetYaw, 0.0F, 20, AbstractLargeMonster.TurnDirection.LEFT, true);
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(2.0F)
               .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 0.25)
               .breakShield(100)
               .stun(35)
               .build();
            this.leivekilth.setActivePartAttack(attackDefinition);
            this.leivekilth.addActiveDamagePart(this.leivekilth.left_forearm);
         }

         if (this.tickCount > 8 && this.tickCount < 17) {
            this.leivekilth.spawnGroundEffects(this.leivekilth.left_forearm.position(), new Vec3(0.0, 0.0, 0.0), 2.0F, 10, 1, 0);
         }
      }

      if (this.tickCount == 18) {
         this.leivekilth.clearActiveDamageParts();
         this.leivekilth.clearHitEntities();
      }

      if (this.tickCount >= 30) {
         this.isExecuting = false;
      }
   }

   public void setRight(boolean right) {
      this.right = right;
   }

   public boolean isExecuting() {
      return this.isExecuting;
   }
}
