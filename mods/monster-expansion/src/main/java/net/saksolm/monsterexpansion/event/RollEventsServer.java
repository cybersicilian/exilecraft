package net.saksolm.monsterexpansion.event;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.config.RollConfig;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class RollEventsServer {
   public static final int ROLL_IFRAME_TICKS = 3;

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent event) {
      if (event.phase == Phase.START && !event.player.level().isClientSide) {
         event.player.getCapability(ModCapabilities.ROLL_DATA).ifPresent(cap -> {
            cap.decreaseCooldown();
            if (cap.isRolling()) {
               cap.decreaseTimer();
               int timer = cap.getTimer();
               if (timer <= 20 && event.player.onGround()) {
               }
            }
         });
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onLivingAttack(LivingAttackEvent event) {
      if (RollConfig.enableRoll) {
         if (event.getEntity() instanceof Player player) {
            player.getCapability(ModCapabilities.ROLL_DATA).ifPresent(cap -> {
               int endLagThreshold = 24;
               if (cap.isRolling() && cap.getTimer() > endLagThreshold && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                  event.setCanceled(true);
               }
            });
         }
      }
   }
}
