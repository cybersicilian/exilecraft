package net.saksolm.monsterexpansion.event;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.saksolm.monsterexpansion.api.PlayerRollEvent;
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
   /** Game time until which each rolling player's damage is cancelled (Exilecraft: set per roll by PlayerRollEvent.Start). */
   private static final Map<UUID, Long> IFRAMES_UNTIL = new HashMap<>();

   public static void startIframes(ServerPlayer player, int ticks) {
      IFRAMES_UNTIL.put(player.getUUID(), player.serverLevel().getGameTime() + ticks);
   }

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
            Long until = IFRAMES_UNTIL.get(player.getUUID());
            if (until != null && player instanceof ServerPlayer serverPlayer && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
               if (serverPlayer.serverLevel().getGameTime() < until) {
                  var attempt = new PlayerRollEvent.Attempt(serverPlayer, event.getSource());
                  if (NeoForge.EVENT_BUS.post(attempt).isCanceled()) return;
                  event.setCanceled(true);
                  NeoForge.EVENT_BUS.post(new PlayerRollEvent.Evaded(serverPlayer, event.getSource(), event.getAmount()));
               } else {
                  IFRAMES_UNTIL.remove(player.getUUID());
               }
            }
         }
      }
   }
}
