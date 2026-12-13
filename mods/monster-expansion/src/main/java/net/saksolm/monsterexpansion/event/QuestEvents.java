package net.saksolm.monsterexpansion.event;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.command.QuestCommand;
import net.saksolm.monsterexpansion.command.TestHuntCommand;
import net.saksolm.monsterexpansion.command.TestLongHuntCommand;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.quest.PartyManager;
import net.saksolm.monsterexpansion.quest.Quest;
import net.saksolm.monsterexpansion.quest.QuestManager;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class QuestEvents {
   @SubscribeEvent
   public static void onServerStarting(ServerStartingEvent event) {
      QuestManager.onServerStarting();
      PartyManager.onServerStarting();
   }

   @SubscribeEvent
   public static void onRegisterCommands(RegisterCommandsEvent event) {
      TestHuntCommand.register(event.getDispatcher());
      TestLongHuntCommand.register(event.getDispatcher());
      QuestCommand.register(event.getDispatcher());
   }

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent.Post event) {
      if (true) {
         if (!event.getEntity().level().isClientSide()) {
            QuestManager.tickForPlayer((ServerPlayer)event.getEntity());
         }
      }
   }

   @SubscribeEvent
   public static void onLevelTick(LevelTickEvent.Post event) {
      if (true) {
         if (!event.getLevel().isClientSide()) {
            if (event.getLevel().getGameTime() % 4L == 0L) {
               QuestManager.tickAllPaths((ServerLevel)event.getLevel());
            }
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOW
   )
   public static void onEntityDied(LivingDeathEvent event) {
      if (!event.isCanceled()) {
         if (!event.getEntity().level().isClientSide()) {
            if (event.getEntity() instanceof ServerPlayer player) {
               QuestManager.onPlayerFainted(player);
            } else {
               QuestManager.onEntityDied(event.getEntity());
            }
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerRespawn(PlayerRespawnEvent event) {
      if (!event.isEndConquered()) {
         if (event.getEntity() instanceof ServerPlayer player && !player.level().isClientSide()) {
            QuestManager.onPlayerRespawned(player);
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         QuestManager.onPlayerDisconnected(player);
         PartyManager.onPlayerDisconnected(player, player.getServer());
      }
   }

   @SubscribeEvent
   public static void onLivingAttack(LivingIncomingDamageEvent event) {
      if (!event.getEntity().level().isClientSide()) {
         UUID victimUuid = event.getEntity().getUUID();
         if (event.getEntity() instanceof LargeMonsterPartEntity<?> part && part.parent != null) {
            victimUuid = part.parent.getUUID();
         }

         Quest victimQuest = QuestManager.getQuestForTarget(victimUuid);
         if (victimQuest != null) {
            if (event.getSource().getEntity() != null) {
               UUID attackerUuid = event.getSource().getEntity().getUUID();
               if (event.getSource().getEntity() instanceof LargeMonsterPartEntity<?> aPart && aPart.parent != null) {
                  attackerUuid = aPart.parent.getUUID();
               }

               Quest attackerQuest = QuestManager.getQuestForTarget(attackerUuid);
               if (attackerQuest == victimQuest) {
                  event.setCanceled(true);
                  return;
               }

               if (event.getSource().getEntity() instanceof ServerPlayer attacker && !victimQuest.isCurrentMember(attacker.getUUID())) {
                  event.setCanceled(true);
                  // Another party's quarry: the blow glances off it, heard and seen, with no action-bar line.
                  attacker.serverLevel().playSound(null, event.getEntity().blockPosition(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK,
                        net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 0.8F);
                  attacker.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANTED_HIT, event.getEntity().getX(),
                        event.getEntity().getY(0.6), event.getEntity().getZ(), 8, 0.3, 0.3, 0.3, 0.1);
               }
            }
         }
      }
   }
}
