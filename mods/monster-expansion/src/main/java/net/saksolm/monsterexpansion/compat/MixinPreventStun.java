package net.saksolm.monsterexpansion.compat;

import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import yesman.epicfight.api.forgeevent.EntityStunEvent;
import yesman.epicfight.world.capabilities.entitypatch.HurtableEntityPatch;

public class MixinPreventStun {
   @SubscribeEvent(
      priority = EventPriority.HIGH
   )
   public static void onEntityStun(EntityStunEvent event) {
      HurtableEntityPatch<?> patch = event.getStunnedEntityPatch();
      if (patch != null
         && patch.getOriginal() != null
         && (patch.getOriginal() instanceof RakothEntity || patch.getOriginal() instanceof AbstractLargeMonster)
         && event.isCancelable()) {
         event.setCanceled(true);
      }
   }
}
