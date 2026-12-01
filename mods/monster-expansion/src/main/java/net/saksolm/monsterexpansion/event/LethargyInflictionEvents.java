package net.saksolm.monsterexpansion.event;

import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class LethargyInflictionEvents {
   @SubscribeEvent
   public static void onFoodEaten(Finish event) {
   }
}
