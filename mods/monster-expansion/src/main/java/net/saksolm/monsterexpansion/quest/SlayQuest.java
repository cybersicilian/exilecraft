package net.saksolm.monsterexpansion.quest;

import net.minecraft.resources.ResourceLocation;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.saksolm.monsterexpansion.entity.ai.control.PathfindingCore;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.network.QuestSyncPacket;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;

public class SlayQuest extends Quest {
   private static final ResourceLocation HEALTH_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "slay_quest.health_modifier");
   private static final int RECALC_INTERVAL = 40;
   private static final int FORCED_RECALC_INTERVAL = 100;
   private static final int DEVIATION_DIST_SQ = 225;
   private static final int SPAWN_RANGE_SQ = 4096;
   private static final int RENDER_LOOK_AHEAD = 25;
   private static final int RENDER_LOOK_BEHIND = 5;
   private static final int LINE_STEPS_MAX = 4;
   private static final int HUNTING_RECALC_INTERVAL = 60;
   private static final int PATH_HIDE_DIST_SQ = 4096;
   private static final ColorParticleOptions PATH_NODE_PARTICLE = new ColorParticleOptions(
      (ParticleType<ColorParticleOptions>)ModParticles.TRACKFLY.get(), 1.0F, 0.92F, 0.45F, 0.15F, 0
   );
   private static final ColorParticleOptions PATH_LINE_PARTICLE = new ColorParticleOptions(
      (ParticleType<ColorParticleOptions>)ModParticles.TRACKFLY.get(), 1.0F, 1.0F, 1.0F, 0.15F, 0
   );
   private final List<EntityType<? extends LivingEntity>> targetTypes;
   private final List<String> targetNames;
   private final List<Boolean> temperedFlags;
   private final List<Float> scaleValues;
   private HuntState huntState;
   private final BlockPos destination;
   private final List<ResourceKey<Biome>> allowedBiomes;
   private volatile List<BlockPos> activePath = List.of();
   private volatile boolean pathPending = false;
   private int recalcTimer = 0;
   private int forcedRecalcTimer = 0;
   private volatile boolean spawningInProgress = false;
   private final List<UUID> allTargetUuids = new ArrayList<>();
   private final List<UUID> spawnedUuids = new ArrayList<>();
   private final Map<UUID, List<BlockPos>> huntingPaths = new HashMap<>();
   private final Map<UUID, Boolean> huntingPathPending = new HashMap<>();
   private final Map<UUID, Integer> huntingNextRecalc = new HashMap<>();
   private final Map<UUID, Double> baseMaxHealths = new HashMap<>();
   private final Map<UUID, Map<String, Float>> basePartMaxHealths = new HashMap<>();
   private final Map<UUID, BlockPos> lastKnownPositions = new HashMap<>();
   private static final int MIN_SPAWN_DISTANCE = 64;
   private static final int RING_STEP = 16;
   private static final int MAX_DEST_CANDIDATES = 12;
   private static final int BIOME_SAMPLE_STEP = 8;
   private static final int BIOME_SAMPLE_RADIUS = 2;
   private static final int ENTITY_SPREAD_RADIUS = 20;
   private static final int SPAWN_ANGLE_STEPS = 5;
   private static final int SPAWN_SEARCH_MAX_RADIUS = 256;
   private static final int SPAWN_SEARCH_RING_STEP = 16;
   private static final int SPAWN_SEARCH_ANGLES = 16;

   public SlayQuest(EntityType<? extends LivingEntity> targetType, String targetName, BlockPos destination) {
      super(null, 3, 60000, 4);
      this.targetTypes = List.of(targetType);
      this.targetNames = List.of(targetName);
      this.temperedFlags = List.of(false);
      this.scaleValues = List.of();
      this.destination = destination;
      this.allowedBiomes = List.of();
      this.huntState = HuntState.PENDING;
   }

   private SlayQuest(EntityType<? extends LivingEntity> targetType, String targetName, BlockPos destination, List<ResourceKey<Biome>> allowedBiomes) {
      super(null, 3, 60000, 4);
      this.targetTypes = List.of(targetType);
      this.targetNames = List.of(targetName);
      this.temperedFlags = List.of(false);
      this.scaleValues = List.of();
      this.destination = destination;
      this.allowedBiomes = List.copyOf(allowedBiomes);
      this.huntState = HuntState.PENDING;
   }

   public SlayQuest(
      List<EntityType<? extends LivingEntity>> targetTypes,
      List<String> targetNames,
      List<Boolean> temperedFlags,
      List<Float> scaleValues,
      BlockPos destination,
      List<ResourceKey<Biome>> allowedBiomes,
      int timeLimitMinutes,
      int maxPlayers
   ) {
      super(null, 3, timeLimitMinutes * 60 * 20, maxPlayers);
      this.targetTypes = List.copyOf(targetTypes);
      this.targetNames = List.copyOf(targetNames);
      this.temperedFlags = List.copyOf(temperedFlags);
      this.scaleValues = List.copyOf(scaleValues);
      this.destination = destination;
      this.allowedBiomes = List.copyOf(allowedBiomes);
      this.huntState = HuntState.PENDING;
   }

   public SlayQuest(UUID targetUuid, String targetName) {
      super(targetUuid, 3, 60000, 4);
      this.targetTypes = List.of();
      this.targetNames = List.of(targetName);
      this.temperedFlags = List.of(false);
      this.scaleValues = List.of();
      this.destination = null;
      this.allowedBiomes = List.of();
      this.huntState = HuntState.HUNTING;
      this.allTargetUuids.add(targetUuid);
      this.spawnedUuids.add(targetUuid);
   }

   public void setActivePath(List<BlockPos> path) {
      this.activePath = path != null && !path.isEmpty() ? List.copyOf(path) : List.of();
      this.pathPending = false;
      if (this.huntState == HuntState.PENDING) {
         this.huntState = HuntState.TRACKING;
      }
   }

   @Override
   protected void onTick(ServerLevel level) {
      if (this.huntState == HuntState.HUNTING) {
         this.tickHunting(level);
      } else {
         this.tickTracking(level);
      }
   }

   private void tickTracking(ServerLevel level) {
      if (this.huntState != HuntState.PENDING) {
         for (UUID uuid : this.getActiveHunters()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(uuid);
            if (player != null && player.blockPosition().distSqr(this.destination) <= 4096.0) {
               this.beginTransitionToHunting(level);
               return;
            }
         }

         this.forcedRecalcTimer++;
         if (++this.recalcTimer >= 40) {
            this.recalcTimer = 0;
            this.maybeRecalculate(level);
         }
      }
   }

   private void maybeRecalculate(ServerLevel level) {
      if (!this.pathPending) {
         ServerPlayer reference = this.getFirstOnlineHunterInLevel(level);
         if (reference != null) {
            boolean forceDue = this.forcedRecalcTimer >= 100;
            BlockPos playerPos = reference.blockPosition();
            double minDistSq = Double.MAX_VALUE;

            for (BlockPos node : this.activePath) {
               double dSq = node.distSqr(playerPos);
               if (dSq < minDistSq) {
                  minDistSq = dSq;
               }
            }

            if (forceDue || minDistSq > 225.0) {
               this.forcedRecalcTimer = 0;
               this.requestNewPath(playerPos);
            }
         }
      }
   }

   private void requestNewPath(BlockPos from) {
      this.pathPending = true;
      PathfindingCore.getInstance().requestPath(from, this.destination, result -> {
         if (result.success) {
            this.setActivePath(result.path);
         } else {
            this.pathPending = false;
         }
      });
   }

   private void beginTransitionToHunting(ServerLevel level) {
      if (!this.spawningInProgress) {
         this.spawningInProgress = true;
         int count = this.targetTypes.size();
         MinecraftServer server = level.getServer();
         CompletableFuture.<List<BlockPos>>supplyAsync(() -> {
            List<BlockPos> plans = new ArrayList<>(count);

            for (int i = 0; i < count; i++) {
               BlockPos preferred = findEntitySpawnPos(level, this.destination, i, count);
               plans.add(findSafeSpawnPlan(level, preferred, this.targetTypes.get(i)));
            }

            return plans;
         }).thenAccept(plans -> server.execute(() -> this.finishTransitionToHunting(level, plans)));
      }
   }

   private void finishTransitionToHunting(ServerLevel level, List<BlockPos> spawnPlans) {
      this.spawningInProgress = false;
      if (this.isActive() && this.huntState == HuntState.TRACKING) {
         this.allTargetUuids.clear();
         this.spawnedUuids.clear();
         int count = this.targetTypes.size();

         for (int i = 0; i < count; i++) {
            LivingEntity entity = (LivingEntity)this.targetTypes.get(i).create(level);
            if (entity == null) {
               this.spawnedUuids.add(null);
            } else {
               BlockPos spawnPos = spawnPlans.get(i);
               entity.moveTo((double)spawnPos.getX() + 0.5, (double)spawnPos.getY(), (double)spawnPos.getZ() + 0.5, 0.0F, 0.0F);
               if (i < this.temperedFlags.size() && this.temperedFlags.get(i) && entity instanceof AbstractLargeMonster<?, ?> monster) {
                  monster.setTempered(true);
               }

               if (i < this.scaleValues.size() && this.scaleValues.get(i) != 1.0F && entity instanceof AbstractLargeMonster<?, ?> monster) {
                  monster.setEntityScale(this.scaleValues.get(i));
               }

               level.addFreshEntity(entity);
               this.allTargetUuids.add(entity.getUUID());
               this.spawnedUuids.add(entity.getUUID());
               this.lastKnownPositions.put(entity.getUUID(), entity.blockPosition());
            }
         }

         if (this.allTargetUuids.size() > 1) {
            for (UUID aUuid : this.allTargetUuids) {
               Entity aEntity = level.getEntity(aUuid);
               if (aEntity instanceof AbstractLargeMonster) {
                  AbstractLargeMonster<?, ?> monsterA = (AbstractLargeMonster<?, ?>)aEntity;

                  for (UUID bUuid : this.allTargetUuids) {
                     if (!aUuid.equals(bUuid)) {
                        monsterA.addThreatExclusion(bUuid);
                     }
                  }
               }
            }
         }

         this.targetUuid = this.allTargetUuids.isEmpty() ? null : this.allTargetUuids.get(0);
         this.huntState = HuntState.HUNTING;
         this.activePath = List.of();
         QuestManager.onTrackingComplete(this);
         this.onParticipantCountChanged(level);
         this.syncAll(level, level.getServer().getTickCount());
      }
   }

   private void tickHunting(ServerLevel level) {
      int count = this.activeHunters.size() + this.faintedPlayers.size();
      this.allTargetUuids.removeIf(uuid -> {
         Entity e = level.getEntity(uuid);
         if (e == null) {
            return false;
         } else {
            if (e instanceof LivingEntity le && le.isDeadOrDying()) {
               return true;
            }

            this.lastKnownPositions.put(uuid, e.blockPosition());
            if (count > 1 && e instanceof LivingEntity monster) {
               AttributeInstance attr = monster.getAttribute(Attributes.MAX_HEALTH);
               if (attr != null && attr.getModifier(HEALTH_MODIFIER_ID) == null) {
                  attr.addTransientModifier(new AttributeModifier(HEALTH_MODIFIER_ID, (double)(count - 1) * 0.5, Operation.ADD_MULTIPLIED_BASE));
               }
            }

            return false;
         }
      });
      if (this.allTargetUuids.isEmpty()) {
         this.completeQuest(level);
      }
   }

   public void onTargetDied(UUID diedUuid, ServerLevel level) {
      if (this.isActive()) {
         this.allTargetUuids.remove(diedUuid);
         this.lastKnownPositions.remove(diedUuid);
         if (diedUuid.equals(this.targetUuid) && !this.allTargetUuids.isEmpty()) {
            this.targetUuid = this.allTargetUuids.get(0);
         }

         if (this.allTargetUuids.isEmpty()) {
            this.completeQuest(level);
         }
      }
   }

   public void markCompleted(ServerLevel level) {
      if (this.isActive()) {
         this.completeQuest(level);
      }
   }

   public void renderPaths(ServerLevel level) {
      int currentTick = level.getServer().getTickCount();
      Set<UUID> allPlayers = new LinkedHashSet<>(this.getActiveHunters());
      allPlayers.addAll(this.faintedPlayers.keySet());

      for (UUID uuid : allPlayers) {
         ServerPlayer player = level.getServer().getPlayerList().getPlayer(uuid);
         if (player != null && player.level() == level) {
            if (this.huntState == HuntState.TRACKING) {
               this.renderTrackingPath(level, player);
            } else if (this.huntState == HuntState.HUNTING) {
               this.renderHuntingPath(level, player, currentTick);
            }
         }
      }
   }

   private void renderTrackingPath(ServerLevel level, ServerPlayer player) {
      if (!(player.blockPosition().distSqr(this.destination) < 4096.0)) {
         List<BlockPos> path = this.activePath;
         if (!path.isEmpty()) {
            int center = this.closestNodeIndex(path, player.blockPosition());
            int start = Math.max(0, center - 5);
            int end = Math.min(path.size(), center + 25);

            for (int i = start; i < end; i++) {
               BlockPos p = path.get(i);
               level.sendParticles(
                  player,
                  PATH_NODE_PARTICLE,
                  false,
                  (double)p.getX() + 0.5,
                  (double)p.getY() + 1.1,
                  (double)p.getZ() + 0.5,
                  2,
                  0.7,
                  0.35,
                  0.7,
                  0.0
               );
               if (i + 1 < end) {
                  this.spawnLineParticlesForPlayer(level, player, p, path.get(i + 1));
               }
            }
         }
      }
   }

   private void renderHuntingPath(ServerLevel level, ServerPlayer player, int currentTick) {
      UUID uuid = player.getUUID();
      if (!this.allTargetUuids.isEmpty()) {
         UUID primaryTarget = this.allTargetUuids.get(0);
         Entity target = level.getEntity(primaryTarget);
         BlockPos targetPos = target != null ? target.blockPosition() : this.lastKnownPositions.get(primaryTarget);
         if (targetPos != null) {
            if (!(player.blockPosition().distSqr(targetPos) < 4096.0)) {
               boolean noPendingPath = !this.huntingPathPending.getOrDefault(uuid, false);
               boolean recalcDue = currentTick >= this.huntingNextRecalc.getOrDefault(uuid, 0);
               boolean noPath = !this.huntingPaths.containsKey(uuid);
               if ((noPath || recalcDue) && noPendingPath) {
                  this.huntingPathPending.put(uuid, true);
                  this.huntingNextRecalc.put(uuid, currentTick + 60);
                  BlockPos from = player.blockPosition();
                  PathfindingCore.getInstance().requestPath(from, targetPos, result -> {
                     this.huntingPaths.put(uuid, result.success ? List.copyOf(result.path) : List.of());
                     this.huntingPathPending.put(uuid, false);
                  });
               }

               List<BlockPos> path = this.huntingPaths.get(uuid);
               if (path != null && !path.isEmpty()) {
                  int center = this.closestNodeIndex(path, player.blockPosition());
                  int start = Math.max(0, center - 5);
                  int end = Math.min(path.size(), center + 25);

                  for (int i = start; i < end; i++) {
                     BlockPos p = path.get(i);
                     level.sendParticles(
                        player,
                        PATH_NODE_PARTICLE,
                        false,
                        (double)p.getX() + 0.5,
                        (double)p.getY() + 1.1,
                        (double)p.getZ() + 0.5,
                        2,
                        0.7,
                        0.35,
                        0.7,
                        0.0
                     );
                     if (i + 1 < end) {
                        this.spawnLineParticlesForPlayer(level, player, p, path.get(i + 1));
                     }
                  }
               }
            }
         }
      }
   }

   private void spawnLineParticlesForPlayer(ServerLevel level, ServerPlayer player, BlockPos a, BlockPos b) {
      double dx = (double)(b.getX() - a.getX());
      double dy = (double)(b.getY() - a.getY());
      double dz = (double)(b.getZ() - a.getZ());
      double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
      int steps = Math.min(4, Math.max(1, (int)dist));

      for (int i = 1; i < steps; i++) {
         double t = (double)i / (double)steps;
         level.sendParticles(
            player,
            PATH_LINE_PARTICLE,
            false,
            (double)a.getX() + 0.5 + dx * t,
            (double)a.getY() + 1.1 + dy * t,
            (double)a.getZ() + 0.5 + dz * t,
            1,
            0.3,
            0.2,
            0.3,
            0.0
         );
      }
   }

   private int closestNodeIndex(List<BlockPos> path, BlockPos pos) {
      int idx = 0;
      double minSq = Double.MAX_VALUE;

      for (int i = 0; i < path.size(); i++) {
         double dSq = path.get(i).distSqr(pos);
         if (dSq < minSq) {
            minSq = dSq;
            idx = i;
         }
      }

      return idx;
   }

   @Override
   protected void onParticipantCountChanged(ServerLevel level) {
      int count = this.activeHunters.size() + this.faintedPlayers.size();
      if (count > 0) {
         for (UUID uuid : this.allTargetUuids) {
            Entity entity = level.getEntity(uuid);
            if (entity instanceof LivingEntity) {
               LivingEntity monster = (LivingEntity)entity;
               AttributeInstance attr = monster.getAttribute(Attributes.MAX_HEALTH);
               if (attr != null) {
                  this.baseMaxHealths.computeIfAbsent(uuid, k -> (double)monster.getMaxHealth());
                  float hpRatio = monster.getHealth() / monster.getMaxHealth();
                  attr.removeModifier(HEALTH_MODIFIER_ID);
                  if (count > 1) {
                     attr.addTransientModifier(new AttributeModifier(HEALTH_MODIFIER_ID, (double)(count - 1) * 0.5, Operation.ADD_MULTIPLIED_BASE));
                  }

                  monster.setHealth(Math.max(1.0F, monster.getMaxHealth() * hpRatio));
                  if (monster instanceof AbstractLargeMonster) {
                     AbstractLargeMonster<?, ?> largeMonster = (AbstractLargeMonster<?, ?>)monster;
                     Map<String, Float> partBases = this.basePartMaxHealths.computeIfAbsent(uuid, k -> {
                        Map<String, Float> map = new HashMap<>();

                        for (String p : largeMonster.getRegisteredPartNames()) {
                           map.put(p, largeMonster.getPartMaxHealth(p));
                        }

                        return map;
                     });
                     float scale = 1.0F + (float)(count - 1) * 0.5F;

                     for (String partName : largeMonster.getRegisteredPartNames()) {
                        Float base = partBases.get(partName);
                        if (base != null && !(base <= 0.0F)) {
                           largeMonster.setScaledPartMaxHealth(partName, base * scale);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   protected void onFailed(ServerLevel level) {
      this.despawnTargets(level);
   }

   @Override
   protected void onAbandoned(ServerLevel level) {
      this.despawnTargets(level);
   }

   private void despawnTargets(ServerLevel level) {
      for (UUID uuid : new ArrayList<>(this.allTargetUuids)) {
         Entity entity = level.getEntity(uuid);
         if (entity != null) {
            if (entity instanceof LivingEntity) {
               LivingEntity monster = (LivingEntity)entity;
               AttributeInstance attr = monster.getAttribute(Attributes.MAX_HEALTH);
               if (attr != null) {
                  attr.removeModifier(HEALTH_MODIFIER_ID);
               }
            }

            entity.remove(RemovalReason.DISCARDED);
         }
      }

      this.allTargetUuids.clear();
   }

   private ServerPlayer getFirstOnlineHunterInLevel(ServerLevel level) {
      for (UUID uuid : this.getActiveHunters()) {
         ServerPlayer p = level.getServer().getPlayerList().getPlayer(uuid);
         if (p != null && p.level() == level) {
            return p;
         }
      }

      return null;
   }

   public static SlayQuest createWithBiomeRestriction(
      EntityType<? extends LivingEntity> targetType,
      String targetName,
      ServerLevel level,
      BlockPos searchOrigin,
      int searchRadius,
      int targetDistance,
      List<ResourceKey<Biome>> allowedBiomes
   ) {
      BlockPos destination = findBiomeDestination(level, searchOrigin, searchRadius, targetDistance, allowedBiomes);
      return destination == null ? null : new SlayQuest(targetType, targetName, destination, allowedBiomes);
   }

   public static SlayQuest createWithBiomeRestriction(
      List<EntityType<? extends LivingEntity>> targetTypes,
      List<String> targetNames,
      List<Boolean> temperedFlags,
      List<Float> scaleValues,
      ServerLevel level,
      BlockPos searchOrigin,
      int searchRadius,
      int targetDistance,
      List<ResourceKey<Biome>> allowedBiomes,
      int timeLimitMinutes,
      int maxPlayers
   ) {
      BlockPos destination = findBiomeDestination(level, searchOrigin, searchRadius, targetDistance, allowedBiomes);
      return destination == null
         ? null
         : new SlayQuest(targetTypes, targetNames, temperedFlags, scaleValues, destination, allowedBiomes, timeLimitMinutes, maxPlayers);
   }

   public static SlayQuest createWithStructureRestriction(
      List<EntityType<? extends LivingEntity>> targetTypes,
      List<String> targetNames,
      List<Boolean> temperedFlags,
      List<Float> scaleValues,
      ServerLevel level,
      BlockPos searchOrigin,
      int searchRadius,
      List<ResourceKey<Structure>> allowedStructures,
      int timeLimitMinutes,
      int maxPlayers
   ) {
      BlockPos destination = findStructureDestination(level, searchOrigin, searchRadius, allowedStructures);
      return destination == null
         ? null
         : new SlayQuest(targetTypes, targetNames, temperedFlags, scaleValues, destination, List.of(), timeLimitMinutes, maxPlayers);
   }

   private static BlockPos findStructureDestination(ServerLevel level, BlockPos origin, int searchRadius, List<ResourceKey<Structure>> structures) {
      Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
      List<Holder<Structure>> holders = new ArrayList<>();

      for (ResourceKey<Structure> key : structures) {
         registry.getHolder(key).ifPresent(holders::add);
      }

      if (holders.isEmpty()) {
         return null;
      } else {
         HolderSet<Structure> holderSet = HolderSet.direct(holders);
         Pair<BlockPos, Holder<Structure>> result = level.getChunkSource().getGenerator().findNearestMapStructure(level, holderSet, origin, searchRadius / 16, false);
         return result == null ? null : (BlockPos)result.getFirst();
      }
   }

   private static BlockPos findBiomeDestination(ServerLevel level, BlockPos origin, int searchRadius, int targetDistance, List<ResourceKey<Biome>> biomes) {
      Predicate<Holder<Biome>> predicate = holder -> holder.unwrapKey().map(biomes::contains).orElse(false);
      Pair<BlockPos, Holder<Biome>> existence = level.findClosestBiome3d(predicate, origin, searchRadius, 8, 8);
      if (existence == null) {
         return null;
      } else {
         for (int dist = targetDistance; dist >= 64; dist -= 16) {
            int angleSteps = Math.max(8, (int)Math.ceil((Math.PI * 2) * (double)dist / 8.0));
            List<BlockPos> candidates = new ArrayList<>();

            for (int i = 0; i < angleSteps; i++) {
               double angle = (Math.PI * 2) * (double)i / (double)angleSteps;
               int cx = origin.getX() + (int)Math.round(Math.cos(angle) * (double)dist);
               int cz = origin.getZ() + (int)Math.round(Math.sin(angle) * (double)dist);
               if (predicate.test(level.getBiome(new BlockPos(cx, 64, cz)))) {
                  candidates.add(new BlockPos(cx, 64, cz));
                  if (candidates.size() >= 12) {
                     break;
                  }
               }
            }

            if (!candidates.isEmpty()) {
               return candidates.stream().max(Comparator.comparingInt(p -> biomeDensityScore(level, p, predicate))).orElse(candidates.get(0));
            }
         }

         BlockPos found = (BlockPos)existence.getFirst();
         return found.distSqr(origin) <= 4096.0 ? null : new BlockPos(found.getX(), 64, found.getZ());
      }
   }

   private static int biomeDensityScore(ServerLevel level, BlockPos pos, Predicate<Holder<Biome>> predicate) {
      int matches = 0;

      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            if (predicate.test(level.getBiome(new BlockPos(pos.getX() + dx * 8, 64, pos.getZ() + dz * 8)))) {
               matches++;
            }
         }
      }

      return matches;
   }

   private static int opennessPenalty(ServerLevel level, BlockPos pos) {
      int sum = 0;
      int sumSq = 0;
      int n = 0;
      int waterCount = 0;
      int centerH = level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
      int dropCount = 0;

      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            int sx = pos.getX() + dx * 4;
            int sz = pos.getZ() + dz * 4;
            if (level.isLoaded(new BlockPos(sx, 64, sz))) {
               int h = level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
               sum += h;
               sumSq += h * h;
               n++;
               BlockState surface = level.getBlockState(new BlockPos(sx, h - 1, sz));
               if (surface.liquid()) {
                  waterCount++;
               }

               if (centerH - h > 3) {
                  dropCount++;
               }
            }
         }
      }

      if (n < 4) {
         return 1073741823;
      } else {
         int variance = sumSq * n - sum * sum;
         if (waterCount > n / 3) {
            variance += 100000;
         }

         if (dropCount > n / 3) {
            variance += 100000;
         }

         return variance;
      }
   }

   private static BlockPos findEntitySpawnPos(ServerLevel level, BlockPos center, int index, int total) {
      if (total > 1 && index != 0) {
         double baseAngle = (Math.PI * 2) * (double)index / (double)total;
         BlockPos best = null;
         int bestScore = Integer.MAX_VALUE;

         for (int step = -5; step <= 5; step++) {
            double angle = baseAngle + (double)step * (Math.PI / 16);
            int x = center.getX() + (int)Math.round(Math.cos(angle) * 20.0);
            int z = center.getZ() + (int)Math.round(Math.sin(angle) * 20.0);
            BlockPos candidate = new BlockPos(x, 64, z);
            int score = opennessPenalty(level, candidate);
            if (score < bestScore) {
               bestScore = score;
               best = candidate;
            }
         }

         return best != null ? best : center.offset((int)Math.round(Math.cos(baseAngle) * 20.0), 0, (int)Math.round(Math.sin(baseAngle) * 20.0));
      } else {
         return center;
      }
   }

   private static int findSafeSpawnY(ServerLevel level, int x, int z, EntityType<? extends LivingEntity> type) {
      EntityDimensions dims = type.getDimensions();
      int footRadius = Math.max(1, (int)Math.ceil((double)dims.width() / 2.0));
      int entityHeight = (int)Math.ceil((double)dims.height());
      int surfaceY = level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z);

      for (int y = surfaceY; y > surfaceY - 32 && y > level.getMinBuildHeight(); y--) {
         if (isBoxClear(level, x, y, z, footRadius, entityHeight) && isValidGround(level, x, y - 1, z, footRadius)) {
            return y;
         }
      }

      return isBoxClear(level, x, surfaceY, z, footRadius, entityHeight) && !level.getBlockState(new BlockPos(x, surfaceY - 1, z)).liquid()
         ? surfaceY
         : Integer.MIN_VALUE;
   }

   private static BlockPos findSafeSpawnPlan(ServerLevel level, BlockPos preferred, EntityType<? extends LivingEntity> type) {
      int y = findSafeSpawnY(level, preferred.getX(), preferred.getZ(), type);
      if (y != Integer.MIN_VALUE) {
         return new BlockPos(preferred.getX(), y, preferred.getZ());
      } else {
         for (int radius = 16; radius <= 256; radius += 16) {
            for (int a = 0; a < 16; a++) {
               double angle = (Math.PI * 2) * (double)a / 16.0;
               int x = preferred.getX() + (int)Math.round(Math.cos(angle) * (double)radius);
               int z = preferred.getZ() + (int)Math.round(Math.sin(angle) * (double)radius);
               y = findSafeSpawnY(level, x, z, type);
               if (y != Integer.MIN_VALUE) {
                  return new BlockPos(x, y, z);
               }
            }
         }

         int fallbackY = level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, preferred.getX(), preferred.getZ());
         return new BlockPos(preferred.getX(), fallbackY, preferred.getZ());
      }
   }

   private static boolean isBoxClear(ServerLevel level, int x, int y, int z, int footRadius, int entityHeight) {
      for (int dx = -footRadius; dx <= footRadius; dx++) {
         for (int dz = -footRadius; dz <= footRadius; dz++) {
            for (int dy = 0; dy < entityHeight; dy++) {
               BlockState state = level.getBlockState(new BlockPos(x + dx, y + dy, z + dz));
               if (state.isSolid() || state.liquid()) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   private static boolean isValidGround(ServerLevel level, int x, int groundY, int z, int footRadius) {
      int solidCount = 0;
      int totalChecks = 0;

      for (int dx = -footRadius; dx <= footRadius; dx++) {
         for (int dz = -footRadius; dz <= footRadius; dz++) {
            totalChecks++;
            BlockState state = level.getBlockState(new BlockPos(x + dx, groundY, z + dz));
            if (state.liquid()) {
               return false;
            }

            if (state.isSolid()) {
               solidCount++;
            }
         }
      }

      return solidCount >= totalChecks / 2;
   }

   @Override
   protected List<QuestSyncPacket.TargetStatus> getTargetStatuses() {
      List<QuestSyncPacket.TargetStatus> statuses = new ArrayList<>();

      for (int i = 0; i < this.targetNames.size(); i++) {
         boolean slain;
         if (i < this.spawnedUuids.size()) {
            UUID spawned = this.spawnedUuids.get(i);
            slain = spawned == null || !this.allTargetUuids.contains(spawned);
         } else {
            slain = false;
         }

         statuses.add(new QuestSyncPacket.TargetStatus(this.targetNames.get(i), slain));
      }

      return statuses;
   }

   @Override
   public String getDisplayName() {
      if (this.targetNames.isEmpty()) {
         return "Slay Quest";
      } else {
         return this.targetNames.size() == 1 ? "Slay " + this.targetNames.get(0) : "Slay " + String.join(", ", this.targetNames);
      }
   }

   /** The kinds to slay, when the quest named them (empty for a hunt begun on one living target). */
   public List<EntityType<? extends LivingEntity>> getTargetTypes() {
      return this.targetTypes;
   }

   public HuntState getHuntState() {
      return this.huntState;
   }

   public List<BlockPos> getActivePath() {
      return this.activePath;
   }

   public BlockPos getDestination() {
      return this.destination;
   }

   public List<ResourceKey<Biome>> getAllowedBiomes() {
      return this.allowedBiomes;
   }

   public boolean hasBiomeRestriction() {
      return !this.allowedBiomes.isEmpty();
   }

   public List<UUID> getAllTargetUuids() {
      return Collections.unmodifiableList(this.allTargetUuids);
   }

   public String getTargetName() {
      return this.targetNames.isEmpty() ? "" : this.targetNames.get(0);
   }
}
