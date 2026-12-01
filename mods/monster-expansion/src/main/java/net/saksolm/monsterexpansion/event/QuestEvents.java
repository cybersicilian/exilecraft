package net.saksolm.monsterexpansion.event;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent.LevelTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.command.QuestCommand;
import net.saksolm.monsterexpansion.command.TestHuntCommand;
import net.saksolm.monsterexpansion.command.TestLongHuntCommand;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.quest.PartyManager;
import net.saksolm.monsterexpansion.quest.Quest;
import net.saksolm.monsterexpansion.quest.QuestManager;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE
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
   public static void onPlayerTick(PlayerTickEvent event) {
      if (event.phase == Phase.END) {
         if (!event.player.level().isClientSide()) {
            QuestManager.tickForPlayer((ServerPlayer)event.player);
         }
      }
   }

   @SubscribeEvent
   public static void onLevelTick(LevelTickEvent event) {
      if (event.phase == Phase.END) {
         if (!event.level.isClientSide()) {
            if (event.level.getGameTime() % 4L == 0L) {
               QuestManager.tickAllPaths((ServerLevel)event.level);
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
   public static void onLivingAttack(LivingAttackEvent event) {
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
                  attacker.displayClientMessage(Component.literal("This target is already being hunted by another party."), true);
               }
            }
         }
      }
   }
}
