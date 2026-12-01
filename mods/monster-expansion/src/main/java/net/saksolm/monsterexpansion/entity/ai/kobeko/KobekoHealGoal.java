package net.saksolm.monsterexpansion.entity.ai.kobeko;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class KobekoHealGoal extends Goal {
   private final KobekoEntity kobeko;
   private LivingEntity owner;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private KobekoHealGoal.Phase currentPhase;

   public KobekoHealGoal(KobekoEntity kobeko) {
      this.kobeko = kobeko;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      LivingEntity owner = this.kobeko.getOwner();
      return owner != null && !owner.isDeadOrDying() ? this.kobeko.getCurrentAbility() == KobekoEntity.Ability.HEAL : false;
   }

   public boolean canContinueToUse() {
      return this.owner != null && !this.owner.isDeadOrDying() && this.isExecuting && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.HEAL;
   }

   public void start() {
      this.owner = this.kobeko.getOwner();
      this.tickCount = 0;
      this.isExecuting = true;
      this.currentPhase = KobekoHealGoal.Phase.START;
      this.kobeko.setHealState(KobekoEntity.HealState.START.ordinal());
      this.kobeko.setHoldingWeapon(false);
   }

   public void stop() {
      this.owner = null;
      this.kobeko.getNavigation().stop();
      this.currentPhase = null;
      if (this.kobeko.getCurrentAbility() == KobekoEntity.Ability.HEAL) {
         this.kobeko.setCurrentAbility(KobekoEntity.Ability.NONE);
      }

      this.kobeko.setHealState(KobekoEntity.HealState.NONE.ordinal());
      if (this.kobeko.getTamedBehavior() != KobekoEntity.TamedBehavior.PASSIVE) {
         this.kobeko.setHoldingWeapon(true);
      }
   }

   public void tick() {
      if (this.owner != null) {
         this.tickCount++;
         switch (this.currentPhase) {
            case START:
               if (this.tickCount > 4) {
                  this.currentPhase = KobekoHealGoal.Phase.CHARGE;
                  this.kobeko.setHealState(KobekoEntity.HealState.CHARGE.ordinal());
                  this.tickCount = 0;
               }

               if (this.tickCount > 1) {
                  this.kobeko.getNavigation().moveTo(this.owner, 1.5);
               }
               break;
            case CHARGE:
               this.kobeko.getNavigation().moveTo(this.owner, 1.5);
               if (this.kobeko.distanceToSqr(this.owner) < 25.0) {
                  this.currentPhase = KobekoHealGoal.Phase.THROW;
                  this.kobeko.setHealState(KobekoEntity.HealState.THROW.ordinal());
                  this.kobeko.getNavigation().stop();
                  this.tickCount = 0;
               }
               break;
            case THROW:
               if (this.tickCount == 2) {
                  this.kobeko.setDeltaMovement(this.kobeko.getDeltaMovement().x, 0.4, this.kobeko.getDeltaMovement().z);
               }

               if (this.tickCount == 7) {
                  this.throwPotion();
               }

               if (this.tickCount > 9) {
                  this.isExecuting = false;
               }
         }
      }
   }

   private void throwPotion() {
      if (this.owner != null && !this.kobeko.level().isClientSide()) {
         ItemStack potionStack = new ItemStack(Items.LINGERING_POTION);
         MobEffectInstance customEffect = new MobEffectInstance(MobEffects.REGENERATION, 20, 4);
         potionStack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.empty(), List.of(customEffect)));
         ThrownPotion thrownPotion = new ThrownPotion(this.kobeko.level(), this.kobeko);
         thrownPotion.setItem(potionStack);
         Vec3 direction = this.owner.position().subtract(this.kobeko.position()).normalize().scale(1.0);
         thrownPotion.shoot(direction.x, direction.y + 0.2, direction.z, 0.75F, 1.0F);
         this.kobeko.level().addFreshEntity(thrownPotion);
      }
   }

   private static enum Phase {
      START,
      CHARGE,
      THROW;
   }
}
