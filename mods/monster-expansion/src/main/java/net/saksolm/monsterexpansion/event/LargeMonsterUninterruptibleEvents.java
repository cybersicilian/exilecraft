package net.saksolm.monsterexpansion.event;

import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

@EventBusSubscriber
public class LargeMonsterUninterruptibleEvents {
   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onLargeMonsterHurt(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof AbstractLargeMonster<?, ?> skrythe) {
         if (skrythe.isApplyingQueuedDamage()) {
            return;
         }

         if (skrythe.isAttacking()) {
            event.setCanceled(true);
            skrythe.queueDamage(event.getSource(), event.getAmount());
         }
      }
   }
}
