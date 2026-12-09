package net.saksolm.monsterexpansion.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.QuestSyncPacket;

public class QuestManager {
   private static final Map<UUID, Quest> questsByTarget = new HashMap<>();
   private static final Map<UUID, Quest> questsByPlayer = new HashMap<>();
   private static final Set<SlayQuest> trackingQuests = new HashSet<>();

   public static void onServerStarting() {
      questsByTarget.clear();
      questsByPlayer.clear();
      trackingQuests.clear();
   }

   public static boolean startQuest(ServerPlayer player, LivingEntity target) {
      UUID playerUuid = player.getUUID();
      UUID targetUuid = target.getUUID();
      ServerLevel level = (ServerLevel)player.level();
      int currentTick = player.getServer().getTickCount();
      if (questsByPlayer.containsKey(playerUuid)) {
         player.sendSystemMessage(Component.literal("You already have an active quest."));
         return false;
      } else {
         Quest existing = questsByTarget.get(targetUuid);
         if (existing != null) {
            if (existing.isOnRejoinCooldown(playerUuid, currentTick)) {
               int secs = existing.getRejoinCooldownSeconds(playerUuid, currentTick);
               player.sendSystemMessage(Component.literal("You left this hunt recently. You can rejoin in " + secs + "s."));
               return false;
            }

            if (existing.isFull()) {
               player.sendSystemMessage(Component.literal("This hunt party is full (4/4)."));
               return false;
            }

            existing.addParticipant(playerUuid, level, currentTick);
            questsByPlayer.put(playerUuid, existing);
         } else {
            SlayQuest quest = new SlayQuest(targetUuid, target.getName().getString());
            quest.addParticipant(playerUuid, level, currentTick);
            questsByTarget.put(targetUuid, quest);
            questsByPlayer.put(playerUuid, quest);
            addPartyMembers(player, quest, level, currentTick);
         }

         return true;
      }
   }

   public static boolean startTrackingQuest(ServerPlayer player, SlayQuest quest) {
      UUID playerUuid = player.getUUID();
      if (questsByPlayer.containsKey(playerUuid)) {
         player.sendSystemMessage(Component.literal("You already have an active quest."));
         return false;
      } else {
         int currentTick = player.getServer().getTickCount();
         ServerLevel level = (ServerLevel)player.level();
         quest.addParticipant(playerUuid, level, currentTick);
         questsByPlayer.put(playerUuid, quest);
         trackingQuests.add(quest);
         addPartyMembers(player, quest, level, currentTick);
         return true;
      }
   }

   public static void tickForPlayer(ServerPlayer player) {
      Quest quest = questsByPlayer.get(player.getUUID());
      if (quest != null) {
         quest.tick((ServerLevel)player.level(), player.getServer().getTickCount());
         if (quest.isComplete()) {
            cleanupQuest(quest);
         }
      }
   }

   public static void tickAllPaths(ServerLevel level) {
      for (SlayQuest quest : trackingQuests) {
         if (quest.isActive()) {
            quest.renderPaths(level);
         }
      }

      for (Quest questx : new ArrayList<>(questsByTarget.values())) {
         if (questx.isActive() && questx instanceof SlayQuest sq) {
            sq.renderPaths(level);
         }
      }
   }

   public static void onEntityDied(LivingEntity victim) {
      UUID victimUuid = victim.getUUID();
      Quest quest = questsByTarget.get(victimUuid);
      if (quest instanceof SlayQuest hq) {
         questsByTarget.remove(victimUuid);
         hq.onTargetDied(victimUuid, (ServerLevel)victim.level());
         if (quest.isComplete()) {
            cleanupQuest(quest);
         }
      }
   }

   public static void onPlayerFainted(ServerPlayer player) {
      Quest quest = questsByPlayer.get(player.getUUID());
      if (quest != null && quest.isActive()) {
         quest.onPlayerFainted(player.getUUID(), (ServerLevel)player.level());
         if (quest.isComplete()) {
            cleanupQuest(quest);
         }
      }
   }

   public static void onPlayerRespawned(ServerPlayer player) {
      Quest quest = questsByPlayer.get(player.getUUID());
      if (quest != null && quest.isActive()) {
         quest.onPlayerRespawned(player.getUUID(), player.getServer().getTickCount(), (ServerLevel)player.level());
      }
   }

   public static boolean abandonQuest(ServerPlayer player) {
      UUID playerUuid = player.getUUID();
      Quest quest = questsByPlayer.get(playerUuid);
      if (quest != null && quest.isActive()) {
         int currentTick = player.getServer().getTickCount();
         quest.abandon(playerUuid, (ServerLevel)player.level(), currentTick);
         questsByPlayer.remove(playerUuid);
         if (quest.isComplete()) {
            cleanupQuest(quest);
         }

         ModNetwork.sendToPlayer(QuestSyncPacket.result(QuestStatus.ABANDONED), player);
         PartyManager.leave(player, player.getServer());
         return true;
      } else {
         player.sendSystemMessage(Component.literal("You are not on an active quest."));
         return false;
      }
   }

   public static void onPlayerDisconnected(ServerPlayer player) {
      Quest quest = questsByPlayer.get(player.getUUID());
      if (quest != null) {
         quest.onPlayerDisconnected(player.getUUID(), (ServerLevel)player.level());
         if (quest.isComplete()) {
            cleanupQuest(quest);
         }
      }
   }

   public static void onTrackingComplete(SlayQuest quest) {
      trackingQuests.remove(quest);

      for (UUID uuid : quest.getAllTargetUuids()) {
         questsByTarget.put(uuid, quest);
      }
   }

   public static Quest getQuestForTarget(UUID targetUuid) {
      return questsByTarget.get(targetUuid);
   }

   /** The quest this player is on, or null (Exilecraft: Exile Core's quest tracker lists it, #2711). */
   public static Quest getQuestForPlayer(UUID playerUuid) {
      return questsByPlayer.get(playerUuid);
   }

   private static void addPartyMembers(ServerPlayer leader, Quest quest, ServerLevel level, int currentTick) {
      Party party = PartyManager.getParty(leader.getUUID());
      if (party != null) {
         for (UUID memberUuid : party.getMemberIds()) {
            if (!memberUuid.equals(leader.getUUID())) {
               if (quest.isFull()) {
                  break;
               }

               if (!questsByPlayer.containsKey(memberUuid)) {
                  ServerPlayer member = leader.getServer().getPlayerList().getPlayer(memberUuid);
                  if (member != null) {
                     quest.addParticipant(memberUuid, level, currentTick);
                     questsByPlayer.put(memberUuid, quest);
                  }
               }
            }
         }
      }
   }

   private static void cleanupQuest(Quest quest) {
      trackingQuests.remove(quest);
      if (quest instanceof SlayQuest sq) {
         for (UUID uuid : sq.getAllTargetUuids()) {
            questsByTarget.remove(uuid);
         }
      } else {
         questsByTarget.remove(quest.getTargetUuid());
      }

      for (UUID uuid : quest.getParticipants()) {
         questsByPlayer.remove(uuid);
      }
   }
}
