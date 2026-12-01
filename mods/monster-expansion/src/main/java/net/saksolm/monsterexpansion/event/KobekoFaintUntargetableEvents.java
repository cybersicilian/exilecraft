package net.saksolm.monsterexpansion.event;

import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class KobekoFaintUntargetableEvents {
   @SubscribeEvent
   public static void onTargetSet(LivingChangeTargetEvent event) {
      if (event.getNewTarget() instanceof KobekoEntity kobekoEntity && kobekoEntity.isFainted()) {
         event.setNewTarget(null);
      }
   }
}
