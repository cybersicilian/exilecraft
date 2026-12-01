package net.saksolm.monsterexpansion.event;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.item.ModItems;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class RhyzaSetBonusEvents {
   @SubscribeEvent
   public static void onPlayerHurt(LivingIncomingDamageEvent event) {
      if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
         return;
      }

      if (isFullSetWorn(player)) {
         if (!player.hasEffect(ModEffects.CLOAKED) && !player.hasEffect(ModEffects.CLOAKED_COOLDOWN)) {
            float healthAfterDamage = player.getHealth() - event.getAmount();
            float healthThreshold = player.getMaxHealth() * 0.25F;
            if (healthAfterDamage <= healthThreshold) {
               player.addEffect(new MobEffectInstance(ModEffects.CLOAKED, 600, 0, false, false));
               player.addEffect(new MobEffectInstance(ModEffects.CLOAKED_COOLDOWN, 1800, 0, false, false));
            }
         }
      }
   }

   public static boolean isFullSetWorn(Player player) {
      ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
      ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
      ItemStack leggings = player.getItemBySlot(EquipmentSlot.LEGS);
      ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
      return helmet.getItem() == ModItems.RHYZA_HELMET.get()
         && chestplate.getItem() == ModItems.RHYZA_CHESTPLATE.get()
         && leggings.getItem() == ModItems.RHYZA_LEGGINGS.get()
         && boots.getItem() == ModItems.RHYZA_BOOTS.get();
   }
}
