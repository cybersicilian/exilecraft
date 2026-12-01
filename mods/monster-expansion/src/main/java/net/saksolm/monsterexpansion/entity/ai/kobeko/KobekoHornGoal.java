package net.saksolm.monsterexpansion.entity.ai.kobeko;

import java.util.EnumSet;
import net.minecraft.core.Holder.Reference;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.item.ModItems;

public class KobekoHornGoal extends Goal {
   private KobekoEntity kobeko;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public KobekoHornGoal(KobekoEntity kobeko) {
      this.kobeko = kobeko;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.kobeko.getTarget() != null && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.HORN;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.HORN;
   }

   public void start() {
      this.kobeko.tookDamageThisTick = false;
      this.tickCount = 0;
      this.isExecuting = true;
      this.kobeko.getNavigation().stop();
      this.kobeko.setRotationManual(true);
      ItemStack horn = ((Item)ModItems.WHISTLEWIND_HORN.get()).getDefaultInstance();
      this.kobeko.setHeldItemStack(horn);
   }

   public void stop() {
      this.isExecuting = false;
      this.kobeko.getNavigation().stop();
      if (this.kobeko.getCurrentAbility() == KobekoEntity.Ability.HORN) {
         this.kobeko.setCurrentAbility(KobekoEntity.Ability.NONE);
      }

      this.kobeko.setTauntState(KobekoEntity.TauntState.NONE.ordinal());
      this.kobeko.setRotationManual(false);
      this.kobeko.setHoldingWeapon(true);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 10) {
         LivingEntity owner = this.kobeko.getOwner();
         if (owner != null) {
            int durationTicks = 320;
            int amplifier = 0;
            owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, durationTicks, amplifier));
            owner.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, durationTicks, amplifier));
         }

         this.kobeko
            .level()
            .playSound(
               null,
               this.kobeko.getX(),
               this.kobeko.getY(),
               this.kobeko.getZ(),
               (SoundEvent)((Reference)SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(1)).get(),
               this.kobeko.getSoundSource(),
               2.0F,
               1.0F
            );
      }

      if (this.tickCount > 40) {
         this.isExecuting = false;
      }
   }
}
