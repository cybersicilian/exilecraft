package net.saksolm.monsterexpansion.event;

import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class KobekoFaintUntargetableEvents {
   @SubscribeEvent
   public static void onTargetSet(LivingChangeTargetEvent event) {
      if (event.getNewAboutToBeSetTarget() instanceof KobekoEntity kobekoEntity && kobekoEntity.isFainted()) {
         event.setNewAboutToBeSetTarget(null);
      }
   }
}
