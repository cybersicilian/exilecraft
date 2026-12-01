package net.saksolm.monsterexpansion.event;

import java.util.Optional;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.config.RollConfig;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class RollEventsServer {
   public static final int ROLL_IFRAME_TICKS = 3;

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent.Pre event) {
      if (!event.getEntity().level().isClientSide) {
         Optional.ofNullable(event.getEntity().getCapability(ModCapabilities.ROLL_DATA)).ifPresent(cap -> {
            cap.decreaseCooldown();
            if (cap.isRolling()) {
               cap.decreaseTimer();
               int timer = cap.getTimer();
               if (timer <= 20 && event.getEntity().onGround()) {
               }
            }
         });
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onLivingAttack(LivingIncomingDamageEvent event) {
      if (RollConfig.enableRoll) {
         if (event.getEntity() instanceof Player player) {
            Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA)).ifPresent(cap -> {
               int endLagThreshold = 24;
               if (cap.isRolling() && cap.getTimer() > endLagThreshold && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                  event.setCanceled(true);
               }
            });
         }
      }
   }
}
