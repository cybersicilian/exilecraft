package net.saksolm.monsterexpansion.event;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class RhyzaInvisiblityEvents {
   @SubscribeEvent
   public static void onMobTarget(LivingChangeTargetEvent event) {
      LivingEntity newTarget = event.getNewAboutToBeSetTarget();
      if (newTarget != null) {
         if (newTarget instanceof RhyzaEntity rhyza && rhyza.isInvisible()) {
            event.setNewAboutToBeSetTarget(null);
         }
      }
   }
}
