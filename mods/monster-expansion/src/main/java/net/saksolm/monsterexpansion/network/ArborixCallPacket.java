package net.saksolm.monsterexpansion.network;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.api.AnimationAPI;
import net.saksolm.monsterexpansion.data.PetOwnershipSavedData;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.ServerDelayedTasks;

public class ArborixCallPacket {
   public static final ResourceLocation CALL_ANIM = new ResourceLocation("monsterexpansion", "animations/whistle.json");
   private static final Map<UUID, double[]> lastCallPos = new HashMap<>();
   private static final Map<UUID, Integer> searchGeneration = new HashMap<>();

   public ArborixCallPacket() {
   }

   public ArborixCallPacket(FriendlyByteBuf buf) {
   }

   public void toBytes(FriendlyByteBuf buf) {
   }

   public boolean handle(Supplier<Context> supplier) {
      Context context = supplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null) {
            this.initiateRecall(player);
         }
      });
      return true;
   }

   private void initiateRecall(ServerPlayer player) {
      CompoundTag data = player.getPersistentData();
      UUID arborixId = PetOwnershipSavedData.get(player.server).getOwnedArborix(player.getUUID());
      if (arborixId != null && data.contains("ArborixLastDim") && data.contains("ArborixLastPos")) {
         String dimStr = data.getString("ArborixLastDim");
         long posLong = data.getLong("ArborixLastPos");
         BlockPos lastKnownPos = BlockPos.of(posLong);
         ResourceLocation dimLoc = new ResourceLocation(dimStr);
         ResourceKey<Level> targetDimKey = ResourceKey.create(Registries.DIMENSION, dimLoc);
         ServerLevel targetLevel = player.server.getLevel(targetDimKey);
         if (targetLevel != null && targetLevel.getEntity(arborixId) instanceof ArborixEntity arborix) {
            this.teleportArborix(player, arborix);
            return;
         }

         int generation = searchGeneration.merge(arborixId, 1, Integer::sum);
         MonsterExpansion.LOGGER
            .debug("Arborix call from {}: starting search #{} for {} in {} near {}", player.getScoreboardName(), generation, arborixId, dimStr, lastKnownPos);
         this.forceLoadChunk(player, targetDimKey, lastKnownPos);
         this.scheduleRecursiveSearch(player, arborixId, targetDimKey, lastKnownPos, generation, 0);
      }
   }

   private void forceLoadChunk(ServerPlayer player, ResourceKey<Level> dimKey, BlockPos pos) {
      ServerLevel targetLevel = player.server.getLevel(dimKey);
      if (targetLevel != null) {
         ChunkPos centerChunk = new ChunkPos(pos);
         targetLevel.getChunkSource().addRegionTicket(TicketType.PORTAL, centerChunk, 2, pos);

         for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
               targetLevel.getChunk(centerChunk.x + x, centerChunk.z + z, ChunkStatus.FULL, true);
            }
         }
      }
   }

   private void scheduleRecursiveSearch(ServerPlayer player, UUID entityUUID, ResourceKey<Level> dimKey, BlockPos lastPos, int generation, int attempt) {
      int delay = attempt < 10 ? 3 : (attempt < 100 ? 10 : 200);
      ServerDelayedTasks.schedule(
         player.server.getTickCount(), delay, () -> this.attemptFindAndTeleport(player, entityUUID, dimKey, lastPos, generation, attempt + 1)
      );
   }

   private void attemptFindAndTeleport(ServerPlayer player, UUID entityUUID, ResourceKey<Level> dimKey, BlockPos lastPos, int generation, int attempt) {
      try {
         if (!Integer.valueOf(generation).equals(searchGeneration.get(entityUUID))) {
            return;
         }

         if (player.hasDisconnected()) {
            return;
         }

         if (!entityUUID.equals(PetOwnershipSavedData.get(player.server).getOwnedArborix(player.getUUID()))) {
            return;
         }

         ServerLevel targetLevel = player.server.getLevel(dimKey);
         if (targetLevel == null) {
            return;
         }

         Entity entity = targetLevel.getEntity(entityUUID);
         if (entity == null) {
            ChunkPos cp = new ChunkPos(lastPos);
            if (targetLevel.hasChunk(cp.x, cp.z)) {
               AABB searchBox = new AABB(lastPos).inflate(64.0);
               List<ArborixEntity> nearby = targetLevel.getEntitiesOfClass(ArborixEntity.class, searchBox, ex -> ex.getUUID().equals(entityUUID));
               if (!nearby.isEmpty()) {
                  entity = (Entity)nearby.get(0);
               }
            }
         }

         if (entity instanceof ArborixEntity arborix) {
            MonsterExpansion.LOGGER.debug("Arborix call: found {} for {} after {} attempts", entityUUID, player.getScoreboardName(), attempt);
            this.teleportArborix(player, arborix);
         } else {
            if (attempt % 20 == 0) {
               MonsterExpansion.LOGGER
                  .debug("Arborix call: still searching for {} near {} in {} ({} attempts so far)", entityUUID, lastPos, dimKey.location(), attempt);
            }

            ChunkPos centerChunk = new ChunkPos(lastPos);
            targetLevel.getChunkSource().addRegionTicket(TicketType.PORTAL, centerChunk, 2, lastPos);
            this.scheduleRecursiveSearch(player, entityUUID, dimKey, lastPos, generation, attempt);
         }
      } catch (Exception var12) {
         MonsterExpansion.LOGGER.error("Arborix call: search for {} hit an unexpected error on attempt {}", entityUUID, attempt, var12);
         this.scheduleRecursiveSearch(player, entityUUID, dimKey, lastPos, generation, attempt);
      }
   }

   private void teleportArborix(ServerPlayer player, ArborixEntity arborix) {
      ServerLevel playerLevel = player.serverLevel();
      ServerLevel entityLevel = (ServerLevel)arborix.level();
      if (!arborix.isVehicle() || arborix.getFirstPassenger() != player) {
         if (arborix.getBehaviorState() == ArborixEntity.BehaviorState.SIT) {
            arborix.setBehaviorState(ArborixEntity.BehaviorState.WANDER);
         }

         if (entityLevel.dimension() == playerLevel.dimension() && arborix.distanceToSqr(player) < 1600.0) {
            this.performCallAnimation(player, arborix);
         } else {
            BlockPos targetPos = this.findSafeTeleportPos(playerLevel, player);
            if (targetPos == null) {
               targetPos = player.blockPosition();
            }

            if (entityLevel.dimension() != playerLevel.dimension()) {
               arborix.ejectPassengers();
               if (arborix.changeDimension(
                  playerLevel,
                  new ITeleporter() {
                     public Entity placeEntity(
                        Entity entity, ServerLevel currentWorld, ServerLevel destWorld, float yaw, Function<Boolean, Entity> repositionEntity
                     ) {
                        return repositionEntity.apply(false);
                     }
                  }
               ) instanceof ArborixEntity movedArborix) {
                  arborix = movedArborix;
               }
            }

            arborix.teleportTo(
               playerLevel,
               (double)targetPos.getX() + 0.5,
               (double)targetPos.getY(),
               (double)targetPos.getZ() + 0.5,
               Collections.emptySet(),
               arborix.getYRot(),
               arborix.getXRot()
            );
            this.performCallAnimation(player, arborix);
         }
      }
   }

   private void performCallAnimation(ServerPlayer player, ArborixEntity arborix) {
      UUID pid = player.getUUID();
      double curX = player.getX();
      double curZ = player.getZ();
      double[] prev = lastCallPos.getOrDefault(pid, new double[]{curX, curZ});
      lastCallPos.put(pid, new double[]{curX, curZ});
      double ddx = curX - prev[0];
      double ddz = curZ - prev[1];
      boolean isMoving = ddx * ddx + ddz * ddz > 0.001;
      if (arborix.isOwnerCalling()) {
         if (player.isSprinting()) {
            arborix.setMountState(2);
         } else if (isMoving && arborix.getMountState() != 2) {
            arborix.setMountState(1);
         }

         this.call(player, player.serverLevel(), arborix);
      } else {
         if (player.isSprinting()) {
            arborix.setMountState(2);
         } else if (isMoving && arborix.getMountState() != 2) {
            arborix.setMountState(1);
         }

         arborix.setOwnerCalling(true);
         this.call(player, player.serverLevel(), arborix);
      }
   }

   private BlockPos findSafeTeleportPos(ServerLevel level, ServerPlayer player) {
      BlockPos playerPos = player.blockPosition();
      float playerYaw = player.getYRot();

      for (int i = 0; i < 10; i++) {
         double distance = 15.0 + level.random.nextDouble() * 10.0;
         float angleRad = (float)Math.toRadians((double)(playerYaw + 180.0F + (level.random.nextFloat() * 120.0F - 60.0F)));
         double xOffset = -Math.sin((double)angleRad) * distance;
         double zOffset = Math.cos((double)angleRad) * distance;
         int targetX = (int)(player.getX() + xOffset);
         int targetZ = (int)(player.getZ() + zOffset);

         for (int yOffset = 4; yOffset >= -4; yOffset--) {
            BlockPos candidatePos = new BlockPos(targetX, playerPos.getY() + yOffset, targetZ);
            if (this.isSafeLocation(level, candidatePos)) {
               return candidatePos;
            }
         }
      }

      return null;
   }

   private boolean isSafeLocation(ServerLevel level, BlockPos pos) {
      if (!level.isInWorldBounds(pos)) {
         return false;
      } else {
         BlockPos below = pos.below();
         if (!level.getBlockState(below).isSolidRender(level, below)) {
            return false;
         } else if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
            return false;
         } else if (!level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
            return false;
         } else {
            return !level.getFluidState(pos).isEmpty() ? false : level.getFluidState(below).isEmpty();
         }
      }
   }

   private void call(ServerPlayer player, Level level, ArborixEntity arborix) {
      AnimationAPI.playPartial(player, CALL_ANIM, 20, false, -1.0F, "torso", "left_arm", "head");
      double pitch = player.getRandom().nextDouble() / 5.0;
      level.playSound(null, player.blockPosition(), (SoundEvent)ModSounds.ARBORIX_CALL.get(), player.getSoundSource(), 1.0F, 0.9F + (float)pitch);
   }
}
