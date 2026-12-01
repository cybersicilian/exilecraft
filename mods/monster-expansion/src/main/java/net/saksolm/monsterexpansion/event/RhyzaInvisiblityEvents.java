package net.saksolm.monsterexpansion.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class RhyzaInvisiblityEvents {
   @SubscribeEvent
   public static void onMobTarget(LivingChangeTargetEvent event) {
      LivingEntity newTarget = event.getNewTarget();
      if (newTarget != null) {
         if (newTarget instanceof RhyzaEntity rhyza && rhyza.isInvisible()) {
            event.setNewTarget(null);
         }
      }
   }
}
