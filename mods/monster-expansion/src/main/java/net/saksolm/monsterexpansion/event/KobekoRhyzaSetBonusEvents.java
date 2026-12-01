package net.saksolm.monsterexpansion.event;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.item.ModItems;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class KobekoRhyzaSetBonusEvents {
   @SubscribeEvent
   public static void onLivingTick(EntityTickEvent.Pre event) {
      if (event.getEntity() instanceof KobekoEntity kobeko && !kobeko.hasEffect(MobEffects.MOVEMENT_SPEED) && isFullSetWorn(kobeko)) {
         kobeko.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, false, false, false));
      }
   }

   public static boolean isFullSetWorn(KobekoEntity kobeko) {
      ItemStack helmet = kobeko.getHelmetStack();
      ItemStack chestplate = kobeko.getChestplateStack();
      return helmet.getItem() == ModItems.RHYZA_KOBEKO_HELMET.get() && chestplate.getItem() == ModItems.RHYZA_KOBEKO_CHESTPLATE.get();
   }
}
