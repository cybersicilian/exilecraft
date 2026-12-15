package net.saksolm.monsterexpansion.network;

import net.minecraft.advancements.AdvancementHolder;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.entity.ai.control.PathfindingCore;
import net.saksolm.monsterexpansion.quest.Party;
import net.saksolm.monsterexpansion.quest.PartyManager;
import net.saksolm.monsterexpansion.quest.QuestManager;
import net.saksolm.monsterexpansion.quest.SlayQuest;
import net.saksolm.monsterexpansion.quest.reward.RewardTable;

public class ServerboundStartQuestPacket implements ModPacket {
   /** Exilecraft (#1472): whether a client may start an upstream quest. Off: the pack's hunts are great hunts on the reeve's board. */
   public static boolean QUEST_BOARD = false;
   private static final int BIOME_SEARCH_RADIUS = 3000;
   private static final int DESTINATION_DISTANCE = 200;
   private final List<ResourceLocation> entityIds;
   private final List<Boolean> temperedFlags;
   private final List<Float> scaleValues;
   private final int timeLimitMinutes;
   private final int maxPlayers;
   private final List<ResourceLocation> biomeIds;
   private final List<ResourceLocation> structureIds;
   private final List<ServerboundStartQuestPacket.RewardData> rewards;
   private final String questId;
   private final List<String> prerequisiteIds;
   private final List<String> advancementPrerequisiteIds;
   private final boolean prerequisiteOr;
   private final boolean oneTime;

   public ServerboundStartQuestPacket(
      List<ResourceLocation> entityIds,
      List<Boolean> temperedFlags,
      List<Float> scaleValues,
      int timeLimitMinutes,
      int maxPlayers,
      List<ResourceLocation> biomeIds,
      List<ResourceLocation> structureIds,
      List<ServerboundStartQuestPacket.RewardData> rewards,
      String questId,
      List<String> prerequisiteIds,
      List<String> advancementPrerequisiteIds,
      boolean prerequisiteOr,
      boolean oneTime
   ) {
      this.entityIds = entityIds;
      this.temperedFlags = temperedFlags;
      this.scaleValues = scaleValues;
      this.timeLimitMinutes = timeLimitMinutes;
      this.maxPlayers = maxPlayers;
      this.biomeIds = biomeIds;
      this.structureIds = structureIds;
      this.rewards = rewards;
      this.questId = questId;
      this.prerequisiteIds = prerequisiteIds;
      this.advancementPrerequisiteIds = advancementPrerequisiteIds;
      this.prerequisiteOr = prerequisiteOr;
      this.oneTime = oneTime;
   }

   public static void encode(ServerboundStartQuestPacket msg, FriendlyByteBuf buf) {
      buf.writeInt(msg.entityIds.size());

      for (ResourceLocation id : msg.entityIds) {
         buf.writeResourceLocation(id);
      }

      for (Boolean t : msg.temperedFlags) {
         buf.writeBoolean(t);
      }

      for (Float s : msg.scaleValues) {
         buf.writeFloat(s);
      }

      buf.writeInt(msg.timeLimitMinutes);
      buf.writeInt(msg.maxPlayers);
      buf.writeInt(msg.biomeIds.size());

      for (ResourceLocation id : msg.biomeIds) {
         buf.writeResourceLocation(id);
      }

      buf.writeInt(msg.structureIds.size());

      for (ResourceLocation id : msg.structureIds) {
         buf.writeResourceLocation(id);
      }

      buf.writeInt(msg.rewards.size());

      for (ServerboundStartQuestPacket.RewardData r : msg.rewards) {
         buf.writeResourceLocation(r.itemId());
         buf.writeInt(r.minCount());
         buf.writeInt(r.maxCount());
         buf.writeFloat(r.chance());
      }

      buf.writeUtf(msg.questId);
      buf.writeInt(msg.prerequisiteIds.size());

      for (String id : msg.prerequisiteIds) {
         buf.writeUtf(id);
      }

      buf.writeInt(msg.advancementPrerequisiteIds.size());

      for (String id : msg.advancementPrerequisiteIds) {
         buf.writeUtf(id);
      }

      buf.writeBoolean(msg.prerequisiteOr);
      buf.writeBoolean(msg.oneTime);
   }

   public static ServerboundStartQuestPacket decode(FriendlyByteBuf buf) {
      int eCount = buf.readInt();
      List<ResourceLocation> entityIds = new ArrayList<>(eCount);

      for (int i = 0; i < eCount; i++) {
         entityIds.add(buf.readResourceLocation());
      }

      List<Boolean> temperedFlags = new ArrayList<>(eCount);

      for (int i = 0; i < eCount; i++) {
         temperedFlags.add(buf.readBoolean());
      }

      List<Float> scaleValues = new ArrayList<>(eCount);

      for (int i = 0; i < eCount; i++) {
         scaleValues.add(buf.readFloat());
      }

      int timeLimitMinutes = buf.readInt();
      int maxPlayers = buf.readInt();
      int bCount = buf.readInt();
      List<ResourceLocation> biomeIds = new ArrayList<>(bCount);

      for (int i = 0; i < bCount; i++) {
         biomeIds.add(buf.readResourceLocation());
      }

      int sCount = buf.readInt();
      List<ResourceLocation> structureIds = new ArrayList<>(sCount);

      for (int i = 0; i < sCount; i++) {
         structureIds.add(buf.readResourceLocation());
      }

      int rCount = buf.readInt();
      List<ServerboundStartQuestPacket.RewardData> rewards = new ArrayList<>(rCount);

      for (int i = 0; i < rCount; i++) {
         rewards.add(new ServerboundStartQuestPacket.RewardData(buf.readResourceLocation(), buf.readInt(), buf.readInt(), buf.readFloat()));
      }

      String questId = buf.readUtf();
      int pCount = buf.readInt();
      List<String> prerequisiteIds = new ArrayList<>(pCount);

      for (int i = 0; i < pCount; i++) {
         prerequisiteIds.add(buf.readUtf());
      }

      int apCount = buf.readInt();
      List<String> advancementPrerequisiteIds = new ArrayList<>(apCount);

      for (int i = 0; i < apCount; i++) {
         advancementPrerequisiteIds.add(buf.readUtf());
      }

      boolean prerequisiteOr = buf.readBoolean();
      boolean oneTime = buf.readBoolean();
      return new ServerboundStartQuestPacket(
         entityIds,
         temperedFlags,
         scaleValues,
         timeLimitMinutes,
         maxPlayers,
         biomeIds,
         structureIds,
         rewards,
         questId,
         prerequisiteIds,
         advancementPrerequisiteIds,
         prerequisiteOr,
         oneTime
      );
   }

   public static void handle(ServerboundStartQuestPacket msg, Supplier<PacketContext> ctx) {
      ctx.get()
         .enqueueWork(
            () -> {
               ServerPlayer player = ctx.get().getSender();
               if (!QUEST_BOARD) {
                  return; // Exilecraft (#1472): the quest board is off; hunts are bounties on the reeve's board
               }
               if (player != null) {
                  ServerLevel level = (ServerLevel)player.level();
                  List<EntityType<? extends LivingEntity>> types = new ArrayList<>();
                  List<String> names = new ArrayList<>();
                  List<Boolean> tempered = new ArrayList<>();
                  List<Float> scales = new ArrayList<>();

                  for (int i = 0; i < msg.entityIds.size(); i++) {
                     ResourceLocation id = msg.entityIds.get(i);
                     EntityType<?> type = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.get(id);
                     if (type != null) {
                        types.add((EntityType<? extends LivingEntity>)type);
                        names.add(formatEntityName(id.getPath()));
                        tempered.add(i < msg.temperedFlags.size() && msg.temperedFlags.get(i));
                        scales.add(i < msg.scaleValues.size() ? msg.scaleValues.get(i) : 1.0F);
                     }
                  }

                  if (types.isEmpty()) {
                     player.sendSystemMessage(Component.literal("Quest failed: no valid entity types."));
                  } else {
                     Party party = PartyManager.getParty(player.getUUID());
                     int partySize = party != null ? party.size() : 1;
                     if (partySize > msg.maxPlayers) {
                        player.sendSystemMessage(Component.literal("Your party is too large for this quest (max " + msg.maxPlayers + " players)."));
                     } else {
                        if (!msg.questId.isEmpty()) {
                           boolean[] blocked = new boolean[]{false};
                           Optional.ofNullable(player.getCapability(ModCapabilities.PLAYER_QUEST_DATA)).ifPresent(data -> {
                              if (msg.oneTime && data.hasCompleted(msg.questId)) {
                                 player.sendSystemMessage(Component.literal("You have already completed this quest."));
                                 blocked[0] = true;
                              } else {
                                 if (!checkAllPrerequisites(player, data::hasCompleted, msg.prerequisiteIds, msg.advancementPrerequisiteIds, msg.prerequisiteOr)
                                    )
                                  {
                                    player.sendSystemMessage(Component.literal("You haven't met the required prerequisites yet."));
                                    blocked[0] = true;
                                 }
                              }
                           });
                           if (blocked[0]) {
                              return;
                           }

                           if ((!msg.prerequisiteIds.isEmpty() || !msg.advancementPrerequisiteIds.isEmpty()) && party != null) {
                              for (UUID memberId : party.getMemberIds()) {
                                 if (!memberId.equals(player.getUUID())) {
                                    ServerPlayer member = player.getServer().getPlayerList().getPlayer(memberId);
                                    if (member != null) {
                                       boolean[] memberBlocked = new boolean[]{false};
                                       Optional.ofNullable(member.getCapability(ModCapabilities.PLAYER_QUEST_DATA))
                                          .ifPresent(
                                             data -> {
                                                if (!checkAllPrerequisites(
                                                   member, data::hasCompleted, msg.prerequisiteIds, msg.advancementPrerequisiteIds, msg.prerequisiteOr
                                                )) {
                                                   memberBlocked[0] = true;
                                                }
                                             }
                                          );
                                       if (memberBlocked[0]) {
                                          player.sendSystemMessage(Component.literal(member.getName().getString() + " hasn't met the required prerequisites yet."));
                                          return;
                                       }
                                    }
                                 }
                              }
                           }
                        }

                        List<ResourceKey<Biome>> biomeKeys = new ArrayList<>();

                        for (ResourceLocation id : msg.biomeIds) {
                           biomeKeys.add(ResourceKey.create(Registries.BIOME, id));
                        }

                        List<ResourceKey<Structure>> structureKeys = new ArrayList<>();

                        for (ResourceLocation id : msg.structureIds) {
                           structureKeys.add(ResourceKey.create(Registries.STRUCTURE, id));
                        }

                        RewardTable rewardTable = null;
                        if (!msg.rewards.isEmpty()) {
                           RewardTable.Builder builder = RewardTable.builder();
                           boolean anyAdded = false;

                           for (ServerboundStartQuestPacket.RewardData r : msg.rewards) {
                              Item item = (Item)BuiltInRegistries.ITEM.get(r.itemId());
                              if (item != null) {
                                 builder.add(() -> item, r.minCount(), r.maxCount(), r.chance());
                                 anyAdded = true;
                              }
                           }

                           if (anyAdded) {
                              try {
                                 rewardTable = builder.build();
                              } catch (Exception var26) {
                              }
                           }
                        }

                        List<EntityType<? extends LivingEntity>> finalTypes = List.copyOf(types);
                        List<String> finalNames = List.copyOf(names);
                        List<Boolean> finalTempered = List.copyOf(tempered);
                        List<Float> finalScales = List.copyOf(scales);
                        List<ResourceKey<Biome>> finalBiomes = List.copyOf(biomeKeys);
                        List<ResourceKey<Structure>> finalStructures = List.copyOf(structureKeys);
                        RewardTable finalRewards = rewardTable;
                        int timeLimit = msg.timeLimitMinutes;
                        int finalMaxPlayers = msg.maxPlayers;
                        BlockPos playerPos = player.blockPosition();
                        String finalQuestId = msg.questId;
                        if (biomeKeys.isEmpty() && structureKeys.isEmpty()) {
                           BlockPos dest = forwardDestination(player);
                           SlayQuest quest = new SlayQuest(finalTypes, finalNames, finalTempered, finalScales, dest, List.of(), timeLimit, finalMaxPlayers);
                           if (!finalQuestId.isEmpty()) {
                              quest.setQuestId(finalQuestId);
                           }

                           if (finalRewards != null) {
                              quest.setRewardTable(finalRewards);
                           }

                           finalizeQuest(player, level, quest, dest, playerPos);
                        } else {
                           player.sendSystemMessage(Component.literal("Searching for a suitable location..."));
                           if (!structureKeys.isEmpty()) {
                              CompletableFuture.<SlayQuest>supplyAsync(
                                    () -> SlayQuest.createWithStructureRestriction(
                                          finalTypes,
                                          finalNames,
                                          finalTempered,
                                          finalScales,
                                          level,
                                          playerPos,
                                          3000,
                                          finalStructures,
                                          timeLimit,
                                          finalMaxPlayers
                                       )
                                 )
                                 .thenAccept(questx -> player.getServer().execute(() -> {
                                       if (questx == null) {
                                          player.sendSystemMessage(Component.literal("The required structure was not found nearby."));
                                       } else {
                                          if (!finalQuestId.isEmpty()) {
                                             questx.setQuestId(finalQuestId);
                                          }

                                          if (finalRewards != null) {
                                             questx.setRewardTable(finalRewards);
                                          }

                                          finalizeQuest(player, level, questx, questx.getDestination(), playerPos);
                                       }
                                    }));
                           } else {
                              CompletableFuture.<SlayQuest>supplyAsync(
                                    () -> SlayQuest.createWithBiomeRestriction(
                                          finalTypes,
                                          finalNames,
                                          finalTempered,
                                          finalScales,
                                          level,
                                          playerPos,
                                          3000,
                                          200,
                                          finalBiomes,
                                          timeLimit,
                                          finalMaxPlayers
                                       )
                                 )
                                 .thenAccept(questx -> player.getServer().execute(() -> {
                                       if (questx == null) {
                                          player.sendSystemMessage(Component.literal("The required biome was not found nearby."));
                                       } else {
                                          if (!finalQuestId.isEmpty()) {
                                             questx.setQuestId(finalQuestId);
                                          }

                                          if (finalRewards != null) {
                                             questx.setRewardTable(finalRewards);
                                          }

                                          finalizeQuest(player, level, questx, questx.getDestination(), playerPos);
                                       }
                                    }));
                           }
                        }
                     }
                  }
               }
            }
         );
      ctx.get().setPacketHandled(true);
   }

   private static void finalizeQuest(ServerPlayer player, ServerLevel level, SlayQuest quest, BlockPos dest, BlockPos playerPos) {
      if (QuestManager.startTrackingQuest(player, quest)) {
         syncChunks(level, playerPos, dest);
         PathfindingCore.getInstance().requestPath(playerPos, dest, result -> {
            if (result.success) {
               quest.setActivePath(result.path);
            }
         });
         player.sendSystemMessage(Component.literal("Quest accepted! Tracking targets at: " + dest.toShortString()));
      }
   }

   private static boolean checkAllPrerequisites(
      ServerPlayer player, Predicate<String> hasCompletedQuest, List<String> questIds, List<String> advancementIds, boolean orMode
   ) {
      if (questIds.isEmpty() && advancementIds.isEmpty()) {
         return true;
      } else if (orMode) {
         for (String id : questIds) {
            if (hasCompletedQuest.test(id)) {
               return true;
            }
         }

         for (String idx : advancementIds) {
            if (hasAdvancement(player, idx)) {
               return true;
            }
         }

         return false;
      } else {
         for (String idxx : questIds) {
            if (!hasCompletedQuest.test(idxx)) {
               return false;
            }
         }

         for (String idxxx : advancementIds) {
            if (!hasAdvancement(player, idxxx)) {
               return false;
            }
         }

         return true;
      }
   }

   private static boolean hasAdvancement(ServerPlayer player, String advancementId) {
      try {
         AdvancementHolder adv = player.getServer().getAdvancements().get(ResourceLocation.parse(advancementId));
         return adv != null && player.getAdvancements().getOrStartProgress(adv).isDone();
      } catch (Exception var3) {
         return false;
      }
   }

   private static String formatEntityName(String path) {
      String[] words = path.split("_");
      StringBuilder sb = new StringBuilder();

      for (String w : words) {
         if (!w.isEmpty()) {
            if (!sb.isEmpty()) {
               sb.append(' ');
            }

            sb.append(Character.toUpperCase(w.charAt(0)));
            if (w.length() > 1) {
               sb.append(w.substring(1));
            }
         }
      }

      return sb.toString();
   }

   private static BlockPos forwardDestination(ServerPlayer player) {
      Vec3 look = player.getLookAngle();
      double xzLen = Math.sqrt(look.x * look.x + look.z * look.z);
      if (xzLen < 1.0E-6) {
         return player.blockPosition().offset(200, 0, 0);
      } else {
         double scale = 200.0 / xzLen;
         return new BlockPos((int)(player.getX() + look.x * scale), 64, (int)(player.getZ() + look.z * scale));
      }
   }

   private static void syncChunks(ServerLevel level, BlockPos from, BlockPos to) {
      ChunkPos startChunk = new ChunkPos(from);
      ChunkPos endChunk = new ChunkPos(to);
      int minCX = Math.min(startChunk.x, endChunk.x) - 2;
      int maxCX = Math.max(startChunk.x, endChunk.x) + 2;
      int minCZ = Math.min(startChunk.z, endChunk.z) - 2;
      int maxCZ = Math.max(startChunk.z, endChunk.z) + 2;

      for (int cx = minCX; cx <= maxCX; cx++) {
         for (int cz = minCZ; cz <= maxCZ; cz++) {
            if (level.hasChunk(cx, cz)) {
               PathfindingCore.getInstance().updateChunkSynchronous(level.getChunk(cx, cz));
            }
         }
      }
   }

   public static record RewardData(ResourceLocation itemId, int minCount, int maxCount, float chance) {
   }
}
