package net.saksolm.monsterexpansion.quest;

import net.minecraft.advancements.AdvancementHolder;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.advancements.Advancement;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.event.CapabilityEvents;
import net.saksolm.monsterexpansion.network.ClientboundQuestDataPacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.PartyMemberInfo;
import net.saksolm.monsterexpansion.network.QuestSyncPacket;
import net.saksolm.monsterexpansion.quest.reward.RewardTable;

public abstract class Quest {
   public static final int MAX_PARTICIPANTS = 4;
   public static final int DEFAULT_FAINT_LIMIT = 3;
   public static final int QUEST_TIMER_TICKS = 60000;
   public static final int TETHER_RADIUS = 100;
   public static final int TETHER_WARN_TICKS = 6000;
   public static final int GRACE_PERIOD_TICKS = 2400;
   public static final int REJOIN_COOLDOWN_TICKS = 6000;
   private static final int SYNC_INTERVAL = 20;
   private static final int GRACE_PENDING = -1;
   protected UUID targetUuid;
   protected final Set<UUID> participants = new LinkedHashSet<>();
   protected final Set<UUID> activeHunters = new LinkedHashSet<>();
   protected final Map<UUID, Integer> faintedPlayers = new LinkedHashMap<>();
   protected final Map<UUID, Integer> tetherWarnings = new HashMap<>();
   private final Map<UUID, Integer> rejoinCooldowns = new HashMap<>();
   @Nullable
   private RewardTable rewardTable;
   @Nullable
   private String questId;
   protected QuestStatus status;
   protected int remainingFaints;
   protected int totalFaints;
   protected int questTimerExpiryTick;
   private int timeLimitTicks;
   private int maxParticipants;
   private int lastTickCount = -1;
   private int lastSyncTick = -1;

   protected Quest(UUID targetUuid, int faintLimit, int timeLimitTicks, int maxParticipants) {
      this.targetUuid = targetUuid;
      this.remainingFaints = faintLimit;
      this.totalFaints = faintLimit;
      this.status = QuestStatus.ACTIVE;
      this.timeLimitTicks = timeLimitTicks;
      this.maxParticipants = Math.max(1, Math.min(4, maxParticipants));
   }

   public final boolean addParticipant(UUID playerUuid, ServerLevel level, int currentTick) {
      if (this.activeHunters.size() + this.faintedPlayers.size() >= this.maxParticipants) {
         return false;
      } else {
         if (this.participants.isEmpty()) {
            this.questTimerExpiryTick = currentTick + this.timeLimitTicks;
            this.lastSyncTick = currentTick;
         }

         this.participants.add(playerUuid);
         this.activeHunters.add(playerUuid);
         this.onParticipantCountChanged(level);
         this.syncAll(level, currentTick);
         return true;
      }
   }

   public final void onPlayerFainted(UUID playerUuid, ServerLevel level) {
      if (this.activeHunters.contains(playerUuid)) {
         this.activeHunters.remove(playerUuid);
         this.faintedPlayers.put(playerUuid, -1);
         this.remainingFaints--;
         this.onParticipantCountChanged(level);
         this.syncAll(level, level.getServer().getTickCount());
         if (this.remainingFaints <= 0) {
            this.failQuest(level);
         }
      }
   }

   public final void onPlayerRespawned(UUID playerUuid, int currentTick, ServerLevel level) {
      if (this.faintedPlayers.containsKey(playerUuid)) {
         this.faintedPlayers.put(playerUuid, currentTick + 2400);
         this.syncAll(level, currentTick);
      }
   }

   public final void abandon(UUID playerUuid, ServerLevel level, int serverTick) {
      boolean wasActive = this.activeHunters.remove(playerUuid);
      boolean wasFainted = this.faintedPlayers.remove(playerUuid) != null;
      this.tetherWarnings.remove(playerUuid);
      if (wasActive || wasFainted) {
         this.rejoinCooldowns.put(playerUuid, serverTick + 6000);
         if (wasActive) {
            this.onParticipantCountChanged(level);
         }

         this.checkTotalAbandonment(level);
         if (this.isActive()) {
            this.syncAll(level, serverTick);
         }
      }
   }

   public final void onPlayerDisconnected(UUID playerUuid, ServerLevel level) {
      boolean wasActive = this.activeHunters.contains(playerUuid);
      boolean wasFainted = this.faintedPlayers.remove(playerUuid) != null;
      this.tetherWarnings.remove(playerUuid);
      if (wasActive) {
         this.activeHunters.remove(playerUuid);
         this.onParticipantCountChanged(level);
      }

      if (wasActive || wasFainted) {
         int currentTick = level.getServer().getTickCount();
         this.rejoinCooldowns.put(playerUuid, currentTick + 6000);
         this.checkTotalAbandonment(level);
         this.syncAll(level, currentTick);
      }
   }

   public final void tick(ServerLevel level, int serverTick) {
      if (serverTick != this.lastTickCount) {
         this.lastTickCount = serverTick;
         if (this.status == QuestStatus.ACTIVE) {
            this.questTick(level, serverTick);
         }
      }
   }

   private void questTick(ServerLevel level, int serverTick) {
      if (serverTick >= this.questTimerExpiryTick) {
         this.onTimerExpired(level);
         this.failQuest(level);
      } else {
         Vec3 targetPos = this.getTargetPosition(level);
         if (targetPos != null) {
            double radiusSq = 10000.0;

            for (UUID uuid : new ArrayList<>(this.activeHunters)) {
               ServerPlayer player = level.getServer().getPlayerList().getPlayer(uuid);
               if (player != null) {
                  boolean outOfRange = player.distanceToSqr(targetPos.x, targetPos.y, targetPos.z) > radiusSq;
                  if (outOfRange) {
                     boolean wasWarning = this.tetherWarnings.containsKey(uuid);
                     int remaining = this.tetherWarnings.getOrDefault(uuid, 6000) - 1;
                     if (remaining <= 0) {
                        this.tetherWarnings.remove(uuid);
                        this.permanentlyRemoveActiveHunter(uuid, level, serverTick);
                     } else {
                        this.tetherWarnings.put(uuid, remaining);
                        if (!wasWarning) {
                           this.syncPlayer(player, serverTick);
                        }
                     }
                  } else if (this.tetherWarnings.remove(uuid) != null) {
                     this.syncPlayer(player, serverTick);
                  }
               }
            }
         } else {
            for (UUID uuidx : new ArrayList<>(this.activeHunters)) {
               Integer remaining = this.tetherWarnings.get(uuidx);
               if (remaining != null) {
                  remaining = remaining - 1;
                  if (remaining <= 0) {
                     this.tetherWarnings.remove(uuidx);
                     this.permanentlyRemoveActiveHunter(uuidx, level, serverTick);
                  } else {
                     this.tetherWarnings.put(uuidx, remaining);
                  }
               }
            }
         }

         for (UUID uuidxx : new ArrayList<>(this.faintedPlayers.keySet())) {
            int expiry = this.faintedPlayers.get(uuidxx);
            if (expiry != -1) {
               ServerPlayer player = level.getServer().getPlayerList().getPlayer(uuidxx);
               if (player != null && targetPos != null) {
                  double radiusSq = 10000.0;
                  if (player.distanceToSqr(targetPos.x, targetPos.y, targetPos.z) <= radiusSq) {
                     this.faintedPlayers.remove(uuidxx);
                     this.activeHunters.add(uuidxx);
                     this.onParticipantCountChanged(level);
                     this.syncPlayer(player, serverTick);
                     continue;
                  }
               }

               if (serverTick >= expiry) {
                  this.faintedPlayers.remove(uuidxx);
                  this.activeHunters.add(uuidxx);
                  this.onParticipantCountChanged(level);
                  this.syncAll(level, serverTick);
               }
            }
         }

         this.onTick(level);
         if (this.status == QuestStatus.ACTIVE) {
            if (serverTick - this.lastSyncTick >= 20) {
               this.lastSyncTick = serverTick;
               this.syncAll(level, serverTick);
            }
         }
      }
   }

   private void permanentlyRemoveActiveHunter(UUID uuid, ServerLevel level, int serverTick) {
      this.activeHunters.remove(uuid);
      this.rejoinCooldowns.put(uuid, serverTick + 6000);
      this.onParticipantCountChanged(level);
      ServerPlayer player = level.getServer().getPlayerList().getPlayer(uuid);
      if (player != null) {
         ModNetwork.sendToPlayer(QuestSyncPacket.cleared(), player);
      }

      this.checkTotalAbandonment(level);
      this.syncAll(level, serverTick);
   }

   private void checkTotalAbandonment(ServerLevel level) {
      if (this.activeHunters.isEmpty() && this.faintedPlayers.isEmpty()) {
         this.onAbandoned(level);
         this.setStatus(QuestStatus.ABANDONED, level);
      }
   }

   protected final void failQuest(ServerLevel level) {
      this.onFailed(level);
      this.setStatus(QuestStatus.FAILED, level);
   }

   protected final void completeQuest(ServerLevel level) {
      this.grantRewards(level);
      this.markQuestCompleted(level);
      this.setStatus(QuestStatus.COMPLETED, level);
   }

   private void markQuestCompleted(ServerLevel level) {
      if (this.questId != null && !this.questId.isEmpty()) {
         Set<UUID> recipients = new LinkedHashSet<>(this.activeHunters);
         recipients.addAll(this.faintedPlayers.keySet());
         if (recipients.isEmpty()) {
            recipients.addAll(this.participants);
         }

         for (UUID uuid : recipients) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(uuid);
            if (player != null) {
               Optional.ofNullable(player.getCapability(ModCapabilities.PLAYER_QUEST_DATA)).ifPresent(data -> {
                  data.markCompleted(this.questId);
                  CapabilityEvents.persistQuestCompletion(player, this.questId);
                  Set<String> completedAdv = new HashSet<>();

                  for (AdvancementHolder adv : player.getServer().getAdvancements().getAllAdvancements()) {
                     if (player.getAdvancements().getOrStartProgress(adv).isDone()) {
                        completedAdv.add(adv.id().toString());
                     }
                  }

                  ModNetwork.sendToPlayer(new ClientboundQuestDataPacket(data.getCompletedIds(), completedAdv), player);
               });
            }
         }
      }
   }

   public final Quest setRewardTable(RewardTable table) {
      this.rewardTable = table;
      return this;
   }

   public final Quest setQuestId(String id) {
      this.questId = id;
      return this;
   }

   private void grantRewards(ServerLevel level) {
      if (this.rewardTable != null) {
         Set<UUID> recipients = new LinkedHashSet<>(this.activeHunters);
         recipients.addAll(this.faintedPlayers.keySet());
         if (recipients.isEmpty()) {
            recipients.addAll(this.participants);
         }

         for (UUID uuid : recipients) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(uuid);
            if (player != null) {
               for (ItemStack stack : this.rewardTable.roll(level.random)) {
                  if (!player.getInventory().add(stack)) {
                     player.drop(stack, false);
                  }
               }
            }
         }
      }
   }

   private void setStatus(QuestStatus newStatus, ServerLevel level) {
      this.status = newStatus;
      Set<UUID> toNotify = new LinkedHashSet<>(this.activeHunters);
      toNotify.addAll(this.faintedPlayers.keySet());
      if (toNotify.isEmpty()) {
         toNotify.addAll(this.participants);
      }

      for (UUID uuid : toNotify) {
         ServerPlayer p = level.getServer().getPlayerList().getPlayer(uuid);
         if (p != null) {
            ModNetwork.sendToPlayer(QuestSyncPacket.result(newStatus), p);
         }
      }
   }

   protected void syncAll(ServerLevel level, int serverTick) {
      Set<UUID> relevant = new LinkedHashSet<>(this.activeHunters);
      relevant.addAll(this.faintedPlayers.keySet());

      for (UUID uuid : relevant) {
         ServerPlayer p = level.getServer().getPlayerList().getPlayer(uuid);
         if (p != null) {
            this.syncPlayer(p, serverTick);
         }
      }
   }

   protected void syncPlayer(ServerPlayer player, int currentTick) {
      if (player != null) {
         UUID uuid = player.getUUID();
         int timerRemaining = Math.max(0, this.questTimerExpiryTick - currentTick);
         int tetherTicks = this.tetherWarnings.getOrDefault(uuid, 0);
         int graceTicks = 0;
         Integer graceExpiry = this.faintedPlayers.get(uuid);
         if (graceExpiry != null && graceExpiry != -1) {
            graceTicks = Math.max(0, graceExpiry - currentTick);
         }

         String text = this.getDisplayName() + " [" + this.activeHunters.size() + "/" + this.maxParticipants + "]";
         List<PartyMemberInfo> members = new ArrayList<>(this.participants.size());

         for (UUID pUuid : this.participants) {
            if (!pUuid.equals(uuid)) {
               ServerPlayer p = player.getServer().getPlayerList().getPlayer(pUuid);
               if (p != null) {
                  members.add(new PartyMemberInfo(p.getDisplayName().getString(), p.getHealth(), p.getMaxHealth(), this.faintedPlayers.containsKey(pUuid)));
               }
            }
         }

         ModNetwork.sendToPlayer(
            new QuestSyncPacket(text, timerRemaining, this.remainingFaints, this.totalFaints, tetherTicks, graceTicks, members, this.getTargetStatuses()),
            player
         );
      }
   }

   protected abstract void onTick(ServerLevel var1);

   public abstract String getDisplayName();

   protected List<QuestSyncPacket.TargetStatus> getTargetStatuses() {
      return List.of();
   }

   protected void onParticipantCountChanged(ServerLevel level) {
   }

   protected void onFailed(ServerLevel level) {
   }

   protected void onTimerExpired(ServerLevel level) {
   }

   protected void onAbandoned(ServerLevel level) {
   }

   protected Vec3 getTargetPosition(ServerLevel level) {
      Entity entity = level.getEntity(this.targetUuid);
      return entity != null ? entity.position() : null;
   }

   public UUID getTargetUuid() {
      return this.targetUuid;
   }

   public QuestStatus getStatus() {
      return this.status;
   }

   public boolean isActive() {
      return this.status == QuestStatus.ACTIVE;
   }

   public boolean isComplete() {
      return this.status != QuestStatus.ACTIVE;
   }

   public Set<UUID> getParticipants() {
      return Collections.unmodifiableSet(this.participants);
   }

   public Set<UUID> getActiveHunters() {
      return Collections.unmodifiableSet(this.activeHunters);
   }

   public boolean isFull() {
      return this.activeHunters.size() + this.faintedPlayers.size() >= this.maxParticipants;
   }

   public boolean hasParticipant(UUID uuid) {
      return this.participants.contains(uuid);
   }

   public boolean isCurrentMember(UUID uuid) {
      return this.activeHunters.contains(uuid) || this.faintedPlayers.containsKey(uuid);
   }

   public boolean isOnRejoinCooldown(UUID uuid, int currentTick) {
      Integer expiry = this.rejoinCooldowns.get(uuid);
      return expiry != null && currentTick < expiry;
   }

   public int getRejoinCooldownSeconds(UUID uuid, int currentTick) {
      Integer expiry = this.rejoinCooldowns.get(uuid);
      return expiry != null && currentTick < expiry ? (expiry - currentTick + 19) / 20 : 0;
   }
}
