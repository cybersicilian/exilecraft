package net.saksolm.monsterexpansion.item;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;

public class VitalityExtractItem extends Item {
   private static final int DRINK_DURATION = 40;
   private static final int WARMUP_DELAY = 10;

   public VitalityExtractItem(Properties properties) {
      super(properties);
   }

   public int getUseDuration(ItemStack stack) {
      return 40;
   }

   // 1.21.1 asks for the entity too; upstream's one-argument form overrode nothing, so the item was used for
   // zero ticks and its charge never built (exilecraft #1470).
   @Override
   public int getUseDuration(ItemStack stack, LivingEntity entity) {
      return this.getUseDuration(stack);
   }

   public UseAnim getUseAnimation(ItemStack stack) {
      return UseAnim.DRINK;
   }

   public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
      player.startUsingItem(hand);
      return InteractionResultHolder.consume(player.getItemInHand(hand));
   }

   public void onUseTick(Level level, LivingEntity livingEntity, ItemStack stack, int count) {
      if (livingEntity instanceof Player player && !level.isClientSide) {
         int ticksUsed = this.getUseDuration(stack) - count;
         if (ticksUsed < 10) {
            return;
         }

         player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 1, false, false));
         int drinkingTicks = ticksUsed - 10;
         if (drinkingTicks % 5 == 0 && player.getHealth() < player.getMaxHealth()) {
            player.heal(1.0F);
            if (drinkingTicks == 0) {
               level.playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
            } else {
               level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.5F, 1.0F + level.random.nextFloat() * 0.4F);
            }
         }
      }
   }

   public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
      if (livingEntity instanceof Player player && !player.getAbilities().instabuild) {
         stack.shrink(1);
         level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1.0F, 1.0F);
      }

      return stack;
   }

   public void releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeLeft) {
      int ticksUsed = this.getUseDuration(stack) - timeLeft;
      if (ticksUsed >= 10 && livingEntity instanceof Player player && !player.getAbilities().instabuild) {
         stack.shrink(1);
         level.playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.5F, 1.2F);
      }
   }
}
