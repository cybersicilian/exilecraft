package net.saksolm.monsterexpansion.entity.ai.kobeko;

import java.util.EnumSet;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class KobekoAttackGoal extends Goal {
   private KobekoEntity kobeko;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private KobekoAttackGoal.Phase currentPhase;

   public KobekoAttackGoal(KobekoEntity kobeko) {
      this.kobeko = kobeko;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.kobeko.getTarget() != null && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.ATTACK;
   }

   public boolean canContinueToUse() {
      return this.currentPhase == KobekoAttackGoal.Phase.CHASE
         ? this.isExecuting && this.canUse()
         : this.isExecuting && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.ATTACK;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.kobeko.getNavigation().stop();
      this.currentPhase = KobekoAttackGoal.Phase.CHASE;
      this.kobeko.setAttackState(KobekoEntity.AttackState.CHARGE.ordinal());
      this.kobeko.setHoldingWeapon(true);
   }

   public void stop() {
      this.isExecuting = false;
      this.currentPhase = null;
      this.kobeko.setAttackState(KobekoEntity.AttackState.NONE.ordinal());
      if (this.kobeko.getCurrentAbility() == KobekoEntity.Ability.ATTACK) {
         this.kobeko.setCurrentAbility(KobekoEntity.Ability.NONE);
      }

      this.kobeko.getNavigation().stop();
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case CHASE:
            if (this.kobeko.getTarget() == null) {
               this.isExecuting = false;
            } else {
               this.kobeko.getNavigation().moveTo(this.kobeko.getTarget().getX(), this.kobeko.getTarget().getY(), this.kobeko.getTarget().getZ(), 1.0);
            }

            if (this.tickCount > 50 || this.kobeko.getTarget() != null && this.kobeko.distanceToSqr(this.kobeko.getTarget()) < 49.0) {
               double attackSpeedModifier = 0.0;
               ItemStack weapon = this.kobeko.getWeaponStack();
               if (!this.kobeko.getWeaponStack().isEmpty()) {
                  attackSpeedModifier = weapon.getAttributeModifiers()
                     .modifiers()
                     .stream()
                     .filter(entry -> entry.slot().test(EquipmentSlot.MAINHAND) && entry.attribute().is(Attributes.ATTACK_SPEED))
                     .mapToDouble(entry -> entry.modifier().amount())
                     .findFirst()
                     .orElse(0.0);
               }

               if (attackSpeedModifier >= -2.6 && this.kobeko.getTarget() != null && this.kobeko.distanceToSqr(this.kobeko.getTarget()) < 16.0) {
                  this.kobeko.setAttackState(KobekoEntity.AttackState.FAST.ordinal());
                  this.currentPhase = KobekoAttackGoal.Phase.FAST;
                  this.tickCount = 0;
               } else if (attackSpeedModifier < -2.6 && this.kobeko.getTarget() != null && this.kobeko.distanceToSqr(this.kobeko.getTarget()) < 36.0) {
                  this.kobeko.setAttackState(KobekoEntity.AttackState.SLOW.ordinal());
                  this.currentPhase = KobekoAttackGoal.Phase.SLOW;
                  this.tickCount = 0;
               } else {
                  this.isExecuting = false;
               }
            } else if (this.kobeko.getTarget() == null) {
               this.isExecuting = false;
            }
            break;
         case FAST:
            if (this.kobeko.getTarget() != null) {
               if (this.tickCount == 7) {
                  this.kobeko.doHurtTarget(this.kobeko.getTarget());
               }

               this.kobeko.getNavigation().moveTo(this.kobeko.getTarget().getX(), this.kobeko.getTarget().getY(), this.kobeko.getTarget().getZ(), 1.0);
            }

            if (this.tickCount > 10) {
               this.isExecuting = false;
            }
            break;
         case SLOW:
            if (this.kobeko.getTarget() != null) {
               if (this.tickCount == 10) {
                  this.kobeko.doHurtTarget(this.kobeko.getTarget());
               }

               this.kobeko.getNavigation().moveTo(this.kobeko.getTarget().getX(), this.kobeko.getTarget().getY(), this.kobeko.getTarget().getZ(), 1.0);
            }

            if (this.tickCount > 15) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      CHASE,
      FAST,
      SLOW;
   }
}
