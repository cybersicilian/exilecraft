package net.saksolm.monsterexpansion.event;

import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class BlindedEffectEvents {
   @SubscribeEvent
   public static void onTargetSet(LivingChangeTargetEvent event) {
      if (event.getEntity().hasEffect(ModEffects.BLINDED) && event.getNewAboutToBeSetTarget() != null) {
         event.setCanceled(true);
      }
   }
}
