package net.saksolm.monsterexpansion.event;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.item.ModItems;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class KobekoSkrytheSetBonusEvents {
   @SubscribeEvent
   public static void onLivingFall(LivingFallEvent event) {
      if (event.getEntity() instanceof KobekoEntity kobeko && isFullSetWorn(kobeko)) {
         float fallDistance = event.getDistance();
         if (fallDistance > 10.0F) {
            event.setDistance(4.0F);
         } else {
            event.setCanceled(true);
         }
      }
   }

   public static boolean isFullSetWorn(KobekoEntity kobeko) {
      ItemStack helmet = kobeko.getHelmetStack();
      ItemStack chestplate = kobeko.getChestplateStack();
      return helmet.getItem() == ModItems.SKRYTHE_KOBEKO_HELMET.get() && chestplate.getItem() == ModItems.SKRYTHE_KOBEKO_CHESTPLATE.get();
   }
}
