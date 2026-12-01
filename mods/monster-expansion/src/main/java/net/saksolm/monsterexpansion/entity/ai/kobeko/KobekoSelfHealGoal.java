package net.saksolm.monsterexpansion.entity.ai.kobeko;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class KobekoSelfHealGoal extends Goal {
   private KobekoEntity kobeko;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public KobekoSelfHealGoal(KobekoEntity kobeko) {
      this.kobeko = kobeko;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.kobeko.getCurrentAbility() == KobekoEntity.Ability.SELF_HEAL;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.canUse();
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.kobeko.getNavigation().stop();
   }

   public void stop() {
      this.isExecuting = false;
      this.kobeko.getNavigation().stop();
      if (this.kobeko.getCurrentAbility() == KobekoEntity.Ability.SELF_HEAL) {
         this.kobeko.setCurrentAbility(KobekoEntity.Ability.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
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

   private void throwPotion() {
      ItemStack potionStack = new ItemStack(Items.SPLASH_POTION);
      MobEffectInstance customEffect = new MobEffectInstance(MobEffects.HEAL, 1, 4);
      potionStack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.empty(), List.of(customEffect)));
      ThrownPotion thrownPotion = new ThrownPotion(this.kobeko.level(), this.kobeko);
      thrownPotion.setItem(potionStack);
      Vec3 direction = new Vec3(0.0, -1.0, 0.0);
      thrownPotion.shoot(direction.x, direction.y, direction.z, 0.75F, 1.0F);
      this.kobeko.level().addFreshEntity(thrownPotion);
   }
}
