package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.Pos;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Per-chunk block-edit versions for room, building, house, and town scan caches (#3419). Every server-side block state
 * change in {@link LevelChunk#setBlockState} bumps its chunk's monotonic stamp (and any immediately adjacent chunk when
 * the changed block sits on a chunk edge, since a room's bounding wall or doorway may lie across the border). A cached
 * scan records {@link #version(ServerLevel)} before scanning and its footprint chunks; while every chunk in that
 * footprint still has {@code stamp <= recorded}, no block inside or bordering it has changed.
 */
public final class ChunkStamps {
    private static final class Dim {
        long latest = 1L;
        final Long2LongOpenHashMap chunks = new Long2LongOpenHashMap();

        Dim() { chunks.defaultReturnValue(0L); }

        long bump(int cx, int cz) {
            long v = ++latest;
            chunks.put(ChunkPos.asLong(cx, cz), v);
            return v;
        }

        void bumpWithNeighbors(int cx, int cz) {
            long v = ++latest;
            chunks.put(ChunkPos.asLong(cx, cz), v);
            chunks.put(ChunkPos.asLong(cx - 1, cz), v);
            chunks.put(ChunkPos.asLong(cx + 1, cz), v);
            chunks.put(ChunkPos.asLong(cx, cz - 1), v);
            chunks.put(ChunkPos.asLong(cx, cz + 1), v);
        }

        void bumpBlock(int x, int z) {
            int cx = x >> 4, cz = z >> 4;
            int lx = x & 15, lz = z & 15;
            long v = ++latest;
            chunks.put(ChunkPos.asLong(cx, cz), v);
            if (lx == 0) chunks.put(ChunkPos.asLong(cx - 1, cz), v);
            else if (lx == 15) chunks.put(ChunkPos.asLong(cx + 1, cz), v);
            if (lz == 0) chunks.put(ChunkPos.asLong(cx, cz - 1), v);
            else if (lz == 15) chunks.put(ChunkPos.asLong(cx, cz + 1), v);
        }
    }

    private static final Map<ResourceKey<Level>, Dim> DIMS = new HashMap<>();
    private static boolean initialized;

    private ChunkStamps() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> {
            if (e.getLevel() instanceof ServerLevel level) {
                ChunkPos cp = e.getChunk().getPos();
                dim(level).bumpWithNeighbors(cp.x, cp.z);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> DIMS.clear());
    }

    /** Called from {@code ChunkBlockChangePaintMixin} whenever a server chunk replaces a block state. */
    public static void mark(LevelChunk chunk, BlockPos pos) {
        if (chunk.getLevel() instanceof ServerLevel level) {
            dim(level).bumpBlock(pos.getX(), pos.getZ());
        }
    }

    /** Explicit invalidation for callers that need to dirty a position outside {@code LevelChunk.setBlockState}. */
    public static void mark(ServerLevel level, BlockPos pos) {
        dim(level).bumpBlock(pos.getX(), pos.getZ());
    }

    /** Current monotonic edit stamp for {@code level}; capture before scanning so concurrent edits invalidate. */
    public static long version(ServerLevel level) {
        return dim(level).latest;
    }

    /** Unique chunk keys covering {@code cells} (and a 1-block halo around them for bounding walls/doors). */
    public static long[] chunksOf(Iterable<Pos> cells) {
        LongOpenHashSet set = new LongOpenHashSet(4);
        for (Pos p : cells) {
            int x = p.x(), z = p.z();
            int cx = x >> 4, cz = z >> 4;
            set.add(ChunkPos.asLong(cx, cz));
            int lx = x & 15, lz = z & 15;
            if (lx == 0) set.add(ChunkPos.asLong(cx - 1, cz));
            else if (lx == 15) set.add(ChunkPos.asLong(cx + 1, cz));
            if (lz == 0) set.add(ChunkPos.asLong(cx, cz - 1));
            else if (lz == 15) set.add(ChunkPos.asLong(cx, cz + 1));
        }
        return set.toLongArray();
    }

    /** Unique chunk keys covering inclusive bounds {@code {minX, minY, minZ, maxX, maxY, maxZ}} plus 1-block wall halo. */
    public static long[] chunksOf(int[] bounds) {
        if (bounds == null || bounds.length < 6) return new long[0];
        int minCx = (bounds[0] - 1) >> 4, maxCx = (bounds[3] + 1) >> 4;
        int minCz = (bounds[2] - 1) >> 4, maxCz = (bounds[5] + 1) >> 4;
        long[] out = new long[(maxCx - minCx + 1) * (maxCz - minCz + 1)];
        int i = 0;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                out[i++] = ChunkPos.asLong(cx, cz);
            }
        }
        return out;
    }

    /** True iff none of {@code chunks} has changed in {@code level} since {@code sinceVersion}. */
    public static boolean unchanged(ServerLevel level, long[] chunks, long sinceVersion) {
        if (sinceVersion <= 0 || chunks == null || chunks.length == 0) return false;
        Dim d = DIMS.get(level.dimension());
        if (d == null) return false;
        if (d.latest == sinceVersion) return true;
        for (long key : chunks) {
            if (d.chunks.get(key) > sinceVersion) return false;
        }
        return true;
    }

    /** True iff no chunk in {@code [minCx..maxCx] x [minCz..maxCz]} has changed since {@code sinceVersion}. */
    public static boolean unchangedBox(ServerLevel level, int minCx, int minCz, int maxCx, int maxCz, long sinceVersion) {
        if (sinceVersion <= 0) return false;
        Dim d = DIMS.get(level.dimension());
        if (d == null) return false;
        if (d.latest == sinceVersion) return true;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (d.chunks.get(ChunkPos.asLong(cx, cz)) > sinceVersion) return false;
            }
        }
        return true;
    }

    /** True iff the chunk holding {@code pos} has not changed since {@code sinceVersion}. */
    public static boolean unchangedChunk(ServerLevel level, BlockPos pos, long sinceVersion) {
        if (sinceVersion <= 0) return false;
        Dim d = DIMS.get(level.dimension());
        if (d == null) return false;
        if (d.latest == sinceVersion) return true;
        return d.chunks.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4)) <= sinceVersion;
    }

    private static Dim dim(ServerLevel level) {
        return DIMS.computeIfAbsent(level.dimension(), k -> new Dim());
    }
}
