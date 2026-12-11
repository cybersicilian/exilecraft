package net.saksolm.monsterexpansion.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.item.DuskrendItem;
import net.saksolm.monsterexpansion.item.MonsterWeapons;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class DuskrendEvents {
   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onPlayerAttacked(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
         ItemStack mainHand = player.getMainHandItem();
         if (MonsterWeapons.of(mainHand) instanceof DuskrendItem duskrendItem) {
            if (!duskrendItem.isCharging(player)) {
               return;
            }

            if (!event.getSource().isDirect()) {
               return;
            }

            if (event.getSource().getDirectEntity() instanceof LivingEntity attacker) {
               event.setCanceled(true);
               duskrendItem.triggerCounter(player, attacker);
               return;
            }

            return;
         }

         return;
      }
   }
}
