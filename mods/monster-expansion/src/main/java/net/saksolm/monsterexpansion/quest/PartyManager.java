package net.saksolm.monsterexpansion.quest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public class PartyManager {
   private static final int INVITE_EXPIRY_TICKS = 1200;
   private static final Map<UUID, Party> partyByMember = new HashMap<>();
   private static final Map<UUID, Party> partyByInvitee = new HashMap<>();
   private static final Map<UUID, Integer> inviteExpiry = new HashMap<>();

   public static void onServerStarting() {
      partyByMember.clear();
      partyByInvitee.clear();
      inviteExpiry.clear();
   }

   public static Party getParty(UUID playerUuid) {
      return partyByMember.get(playerUuid);
   }

   public static boolean invite(ServerPlayer leader, ServerPlayer target, int currentTick) {
      UUID leaderId = leader.getUUID();
      UUID targetId = target.getUUID();
      if (leaderId.equals(targetId)) {
         leader.sendSystemMessage(Component.literal("You can't invite yourself."));
         return false;
      } else if (partyByMember.containsKey(targetId)) {
         leader.sendSystemMessage(Component.literal(target.getDisplayName().getString() + " is already in a party."));
         return false;
      } else {
         Party party = partyByMember.get(leaderId);
         if (party == null) {
            party = new Party(leaderId);
            partyByMember.put(leaderId, party);
         } else if (!party.isLeader(leaderId)) {
            leader.sendSystemMessage(Component.literal("Only the party leader can send invites."));
            return false;
         }

         if (party.size() >= 4) {
            leader.sendSystemMessage(Component.literal("Your party is already full."));
            return false;
         } else {
            partyByInvitee.put(targetId, party);
            inviteExpiry.put(targetId, currentTick + 1200);
            leader.sendSystemMessage(Component.literal("Invite sent to " + target.getDisplayName().getString() + "."));
            target.sendSystemMessage(Component.literal(leader.getDisplayName().getString() + " invited you to a party. Type /quest party accept to join."));
            return true;
         }
      }
   }

   public static boolean accept(ServerPlayer player, int currentTick) {
      UUID playerId = player.getUUID();
      Party party = partyByInvitee.get(playerId);
      if (party == null) {
         player.sendSystemMessage(Component.literal("You have no pending party invite."));
         return false;
      } else if (currentTick > inviteExpiry.getOrDefault(playerId, 0)) {
         partyByInvitee.remove(playerId);
         inviteExpiry.remove(playerId);
         player.sendSystemMessage(Component.literal("Your party invite has expired."));
         return false;
      } else if (partyByMember.containsKey(playerId)) {
         partyByInvitee.remove(playerId);
         inviteExpiry.remove(playerId);
         player.sendSystemMessage(Component.literal("You are already in a party."));
         return false;
      } else if (party.size() >= 4) {
         partyByInvitee.remove(playerId);
         inviteExpiry.remove(playerId);
         player.sendSystemMessage(Component.literal("The party is now full."));
         return false;
      } else {
         party.addMember(playerId);
         partyByMember.put(playerId, party);
         partyByInvitee.remove(playerId);
         inviteExpiry.remove(playerId);
         String joinMsg = player.getDisplayName().getString() + " joined the party.";

         for (UUID memberId : party.getMemberIds()) {
            ServerPlayer member = player.getServer().getPlayerList().getPlayer(memberId);
            if (member != null) {
               member.sendSystemMessage(Component.literal(joinMsg));
            }
         }

         return true;
      }
   }

   public static void leave(ServerPlayer player, MinecraftServer server) {
      UUID playerId = player.getUUID();
      partyByInvitee.remove(playerId);
      inviteExpiry.remove(playerId);
      Party party = partyByMember.get(playerId);
      if (party == null) {
         player.sendSystemMessage(Component.literal("You are not in a party."));
      } else {
         if (party.isLeader(playerId)) {
            dissolveWithMessage(party, server, "The party leader left. Party disbanded.");
         } else {
            party.removeMember(playerId);
            partyByMember.remove(playerId);
            player.sendSystemMessage(Component.literal("You left the party."));
            String msg = player.getDisplayName().getString() + " left the party.";

            for (UUID memberId : party.getMemberIds()) {
               ServerPlayer member = server.getPlayerList().getPlayer(memberId);
               if (member != null) {
                  member.sendSystemMessage(Component.literal(msg));
               }
            }
         }
      }
   }

   public static void dissolve(Party party, MinecraftServer server) {
      for (UUID memberId : party.getMemberIds()) {
         partyByMember.remove(memberId);
      }

      clearInvites(party);
   }

   public static void onPlayerDisconnected(ServerPlayer player, MinecraftServer server) {
      UUID playerId = player.getUUID();
      partyByInvitee.remove(playerId);
      inviteExpiry.remove(playerId);
      Party party = partyByMember.get(playerId);
      if (party != null) {
         if (party.isLeader(playerId)) {
            dissolveWithMessage(party, server, "Party leader disconnected. Party disbanded.");
         } else {
            party.removeMember(playerId);
            partyByMember.remove(playerId);
            String msg = player.getDisplayName().getString() + " disconnected and left the party.";

            for (UUID memberId : party.getMemberIds()) {
               ServerPlayer member = server.getPlayerList().getPlayer(memberId);
               if (member != null) {
                  member.sendSystemMessage(Component.literal(msg));
               }
            }
         }
      }
   }

   private static void dissolveWithMessage(Party party, MinecraftServer server, String message) {
      for (UUID memberId : party.getMemberIds()) {
         partyByMember.remove(memberId);
         ServerPlayer member = server.getPlayerList().getPlayer(memberId);
         if (member != null) {
            member.sendSystemMessage(Component.literal(message));
         }
      }

      clearInvites(party);
   }

   private static void clearInvites(Party party) {
      Set<UUID> toRemove = new HashSet<>();

      for (Entry<UUID, Party> e : partyByInvitee.entrySet()) {
         if (e.getValue() == party) {
            toRemove.add(e.getKey());
         }
      }

      toRemove.forEach(uuid -> {
         partyByInvitee.remove(uuid);
         inviteExpiry.remove(uuid);
      });
   }
}
