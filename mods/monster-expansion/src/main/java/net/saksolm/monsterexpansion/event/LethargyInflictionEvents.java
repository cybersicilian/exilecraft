package net.saksolm.monsterexpansion.event;

import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Finish;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class LethargyInflictionEvents {
   @SubscribeEvent
   public static void onFoodEaten(Finish event) {
   }
}
