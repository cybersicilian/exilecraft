package net.saksolm.monsterexpansion.event;

import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

@EventBusSubscriber
public class LargeMonsterUninterruptibleEvents {
   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onLargeMonsterHurt(LivingHurtEvent event) {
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
