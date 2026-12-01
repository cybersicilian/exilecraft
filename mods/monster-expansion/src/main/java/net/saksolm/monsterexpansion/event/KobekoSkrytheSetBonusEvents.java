package net.saksolm.monsterexpansion.event;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.item.ModItems;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE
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
