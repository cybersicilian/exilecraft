package net.saksolm.monsterexpansion.entity.ai.control;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.material.FluidState;

public class PathfindingCore {
   private static final PathfindingCore INSTANCE = new PathfindingCore();
   private final ExecutorService executor;
   private final ExecutorService cacheUpdateExecutor;
   private final Map<Long, PathfindingCore.CachedChunk> regionCache = new ConcurrentHashMap<>();

   private PathfindingCore() {
      int threads = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
      this.executor = Executors.newFixedThreadPool(threads, r -> {
         Thread t = new Thread(r, "Pathfinder-Worker");
         t.setDaemon(true);
         return t;
      });
      this.cacheUpdateExecutor = Executors.newSingleThreadExecutor(r -> {
         Thread t = new Thread(r, "Pathfinder-Cache-Updater");
         t.setDaemon(true);
         return t;
      });
   }

   public static PathfindingCore getInstance() {
      return INSTANCE;
   }

   public void onChunkLoadOrUpdate(Level level, ChunkAccess chunk) {
      if (chunk != null) {
         this.cacheUpdateExecutor.submit(() -> {
            try {
               PathfindingCore.CachedChunk newCache = this.createSnapshot(chunk);
               this.regionCache.put(chunk.getPos().toLong(), newCache);
            } catch (Exception var3) {
               var3.printStackTrace();
            }
         });
      }
   }

   public void updateChunkSynchronous(ChunkAccess chunk) {
      if (chunk != null) {
         PathfindingCore.CachedChunk newCache = this.createSnapshot(chunk);
         this.regionCache.put(chunk.getPos().toLong(), newCache);
      }
   }

   public void onChunkUnload(ChunkPos pos) {
      this.regionCache.remove(pos.toLong());
   }

   public boolean isChunkCached(int chunkX, int chunkZ) {
      return this.regionCache.containsKey(ChunkPos.asLong(chunkX, chunkZ));
   }

   public int getBlockTypeSafe(int worldX, int worldY, int worldZ) {
      long chunkKey = ChunkPos.asLong(worldX >> 4, worldZ >> 4);
      PathfindingCore.CachedChunk chunk = this.regionCache.get(chunkKey);
      return chunk == null ? 4 : chunk.getBlockType(worldX & 15, worldY, worldZ & 15);
   }

   public int getSurfaceY(int worldX, int worldZ) {
      long chunkKey = ChunkPos.asLong(worldX >> 4, worldZ >> 4);
      PathfindingCore.CachedChunk chunk = this.regionCache.get(chunkKey);
      return chunk == null ? -64 : chunk.getSurfaceHeight(worldX & 15, worldZ & 15);
   }

   public int getTerrainSurfaceY(int worldX, int worldZ) {
      long chunkKey = ChunkPos.asLong(worldX >> 4, worldZ >> 4);
      PathfindingCore.CachedChunk chunk = this.regionCache.get(chunkKey);
      return chunk == null ? -64 : chunk.getTerrainHeight(worldX & 15, worldZ & 15);
   }

   public void requestPath(BlockPos start, BlockPos target, Consumer<PathfindingCore.PathResult> callback) {
      this.executor.submit(() -> {
         try {
            if (start == null || target == null) {
               callback.accept(new PathfindingCore.PathResult(false, "Invalid start/end", null));
               return;
            }

            double distSq = start.distSqr(target);
            List<BlockPos> path;
            if (distSq > 4096.0) {
               path = new HierarchicalPathfinder().findPath(start, target);
            } else {
               path = new AStarPathfinder().findPath(start, target);
            }

            if (path != null && !path.isEmpty()) {
               callback.accept(new PathfindingCore.PathResult(true, "Path Found", path));
            } else {
               callback.accept(new PathfindingCore.PathResult(false, "No Path Found", null));
            }
         } catch (Exception var6) {
            var6.printStackTrace();
            callback.accept(new PathfindingCore.PathResult(false, "Error: " + var6.getMessage(), null));
         }
      });
   }

   private PathfindingCore.CachedChunk createSnapshot(ChunkAccess chunk) {
      ChunkPos pos = chunk.getPos();
      PathfindingCore.CachedChunk newCache = new PathfindingCore.CachedChunk(pos.x, pos.z);
      newCache.snapshotFrom(chunk);
      return newCache;
   }

   private static class CachedChunk {
      public final int x;
      public final int z;
      private final Map<Integer, long[]> sections = new ConcurrentHashMap<>();
      private final short[] heightMap = new short[256];
      private final short[] heightMapNoLeaves = new short[256];
      private static final int MIN_Y = -64;
      private static final int MAX_Y = 320;

      public CachedChunk(int x, int z) {
         this.x = x;
         this.z = z;
      }

      public void snapshotFrom(ChunkAccess chunk) {
         int minSection = chunk.getMinBuildHeight() >> 4;
         int maxSection = chunk.getMaxBuildHeight() >> 4;
         int startX = this.x << 4;
         int startZ = this.z << 4;
         MutableBlockPos mutablePos = new MutableBlockPos();

         for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
               int surfaceY = chunk.getHeight(Types.MOTION_BLOCKING, startX + lx, startZ + lz);
               this.heightMap[lz * 16 + lx] = (short)surfaceY;
               int terrainY = chunk.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, startX + lx, startZ + lz);
               this.heightMapNoLeaves[lz * 16 + lx] = (short)terrainY;
            }
         }

         for (int secY = minSection; secY < maxSection; secY++) {
            long[] compressedData = new long[128];
            boolean hasNonAir = false;

            for (int ly = 0; ly < 16; ly++) {
               for (int lz = 0; lz < 16; lz++) {
                  for (int lx = 0; lx < 16; lx++) {
                     int worldY = (secY << 4) + ly;
                     mutablePos.set(startX + lx, worldY, startZ + lz);
                     int type = PathfindingCore.Palette.fromState(chunk.getBlockState(mutablePos), chunk, mutablePos);
                     if (type != 0) {
                        hasNonAir = true;
                        this.setBitData(compressedData, lx, ly, lz, type);
                     }
                  }
               }
            }

            if (hasNonAir) {
               this.sections.put(secY, compressedData);
            }
         }
      }

      public int getBlockType(int localX, int worldY, int localZ) {
         if (worldY < -64) {
            return 4;
         } else if (worldY >= 320) {
            return 0;
         } else {
            long[] data = this.sections.get(worldY >> 4);
            if (data == null) {
               return 0;
            } else {
               int blockIndex = (worldY & 15) << 8 | localZ << 4 | localX;
               return (int)(data[blockIndex >>> 5] >>> ((blockIndex & 31) << 1) & 3L);
            }
         }
      }

      public int getSurfaceHeight(int localX, int localZ) {
         return localX >= 0 && localX <= 15 && localZ >= 0 && localZ <= 15 ? this.heightMap[localZ * 16 + localX] : -64;
      }

      public int getTerrainHeight(int localX, int localZ) {
         return localX >= 0 && localX <= 15 && localZ >= 0 && localZ <= 15 ? this.heightMapNoLeaves[localZ * 16 + localX] : -64;
      }

      private void setBitData(long[] data, int x, int y, int z, int type) {
         int blockIndex = y << 8 | z << 4 | x;
         int longIndex = blockIndex >>> 5;
         int shift = (blockIndex & 31) << 1;
         data[longIndex] &= ~(3L << shift);
         data[longIndex] |= (long)(type & 3) << shift;
      }
   }

   public static class Palette {
      public static final int PASSABLE = 0;
      public static final int SOLID = 1;
      public static final int FLUID = 2;
      public static final int AVOID = 3;
      public static final int UNKNOWN = 4;

      public static int fromState(BlockState state, BlockGetter level, BlockPos pos) {
         if (state.isAir()) {
            return 0;
         } else {
            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty() && !state.is(Blocks.LAVA)) {
               return 2;
            } else if (state.is(Blocks.LAVA)
               || state.is(Blocks.MAGMA_BLOCK)
               || state.is(Blocks.FIRE)
               || state.is(Blocks.SOUL_FIRE)
               || state.is(Blocks.SWEET_BERRY_BUSH)
               || state.is(Blocks.CACTUS)) {
               return 3;
            } else {
               return state.getCollisionShape(level, pos).isEmpty() ? 0 : 1;
            }
         }
      }
   }

   public static class PathResult {
      public final boolean success;
      public final String message;
      public final List<BlockPos> path;

      public PathResult(boolean s, String m, List<BlockPos> p) {
         this.success = s;
         this.message = m;
         this.path = p;
      }
   }
}
