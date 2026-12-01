package net.saksolm.monsterexpansion.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.item.DuskrendItem;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE
)
public class DuskrendEvents {
   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onPlayerAttacked(LivingAttackEvent event) {
      if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
         ItemStack mainHand = player.getMainHandItem();
         if (mainHand.getItem() instanceof DuskrendItem duskrendItem) {
            if (!duskrendItem.isCharging(player)) {
               return;
            }

            if (event.getSource().isIndirect()) {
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
