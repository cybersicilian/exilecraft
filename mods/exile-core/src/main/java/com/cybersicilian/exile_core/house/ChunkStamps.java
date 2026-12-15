package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Per-chunk block-edit versions for room, building, house, and town scan caches (#3419). Every server-side block state
 * change in {@link LevelChunk#setBlockState} bumps its chunk's monotonic stamp (and any immediately adjacent chunk when
 * the changed block sits on a chunk edge, since a room's bounding wall or doorway may lie across the border). A cached
 * scan records {@link #version(ServerLevel)} before scanning and its footprint chunks; while every chunk in that
 * footprint still has {@code stamp <= recorded}, no block inside or bordering it has changed.
 *
 * <p>What a scan sees besides blocks is stamped too: hung decor (paintings, item frames and what they hold, the
 * furniture {@link LevelBlockGrid} reads from entities) as it comes, goes or is changed. Changes no scan can see are
 * left out ({@link #quiet}): a door swinging, a crop or sapling growing, a redstone pulse, so a lived-in town's chunks
 * stay clean. What a room's reading takes from the moment (its animals, a creature in a jar, the season's cold) is not
 * stamped: each cache bounds that by its own lifetime.
 */
public final class ChunkStamps {
    /** One dimension's stamps. Locked, since a mod may set a block off the server thread. */
    private static final class Dim {
        private long latest = 1L;
        private final Long2LongOpenHashMap chunks = new Long2LongOpenHashMap();

        Dim() { chunks.defaultReturnValue(0L); }

        synchronized long latest() { return latest; }

        synchronized void bumpWithNeighbors(int cx, int cz) {
            long v = ++latest;
            chunks.put(ChunkPos.asLong(cx, cz), v);
            chunks.put(ChunkPos.asLong(cx - 1, cz), v);
            chunks.put(ChunkPos.asLong(cx + 1, cz), v);
            chunks.put(ChunkPos.asLong(cx, cz - 1), v);
            chunks.put(ChunkPos.asLong(cx, cz + 1), v);
        }

        synchronized void bumpBlock(int x, int z) {
            int cx = x >> 4, cz = z >> 4;
            int lx = x & 15, lz = z & 15;
            long v = ++latest;
            chunks.put(ChunkPos.asLong(cx, cz), v);
            if (lx == 0) chunks.put(ChunkPos.asLong(cx - 1, cz), v);
            else if (lx == 15) chunks.put(ChunkPos.asLong(cx + 1, cz), v);
            if (lz == 0) chunks.put(ChunkPos.asLong(cx, cz - 1), v);
            else if (lz == 15) chunks.put(ChunkPos.asLong(cx, cz + 1), v);
        }

        /** Whether every chunk key is at or below {@code since}. */
        synchronized boolean clean(long[] keys, long since) {
            if (latest == since) return true;
            for (long key : keys) if (chunks.get(key) > since) return false;
            return true;
        }

        synchronized boolean cleanBox(int minCx, int minCz, int maxCx, int maxCz, long since) {
            if (latest == since) return true;
            for (int cx = minCx; cx <= maxCx; cx++)
                for (int cz = minCz; cz <= maxCz; cz++)
                    if (chunks.get(ChunkPos.asLong(cx, cz)) > since) return false;
            return true;
        }
    }

    /** Same-block property changes no room scan or reading can see (a door's swing is handled by its block). */
    private static final Set<Property<?>> QUIET = Set.of(BlockStateProperties.AGE_1, BlockStateProperties.AGE_2,
            BlockStateProperties.AGE_3, BlockStateProperties.AGE_4, BlockStateProperties.AGE_5, BlockStateProperties.AGE_7,
            BlockStateProperties.AGE_15, BlockStateProperties.AGE_25, BlockStateProperties.STAGE, BlockStateProperties.POWERED,
            BlockStateProperties.POWER, BlockStateProperties.MOISTURE, BlockStateProperties.DISTANCE,
            BlockStateProperties.TRIGGERED);

    private static final Map<ResourceKey<Level>, Dim> DIMS = new ConcurrentHashMap<>();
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
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> hung(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((EntityLeaveLevelEvent e) -> hung(e.getEntity()));
        // An item frame's picture is furniture too: putting one in or knocking it out changes the room (#851).
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (e.getTarget() instanceof ItemFrame) hung(e.getTarget());
        });
        NeoForge.EVENT_BUS.addListener((AttackEntityEvent e) -> {
            if (e.getTarget() instanceof ItemFrame) hung(e.getTarget());
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> DIMS.clear());
    }

    private static void hung(Entity e) {
        if (e.level() instanceof ServerLevel level && LevelBlockGrid.hangs(e)) mark(level, e.blockPosition());
    }

    /** Called from {@code ChunkBlockChangePaintMixin} whenever a server chunk replaces a block state. */
    public static void mark(LevelChunk chunk, BlockPos pos, BlockState was, BlockState now) {
        if (chunk.getLevel() instanceof ServerLevel level && !quiet(was, now)) {
            dim(level).bumpBlock(pos.getX(), pos.getZ());
        }
    }

    /**
     * Whether a change is one no room can see: the same block, a door swinging (a door is a door, open or shut), or
     * only {@link #QUIET} properties changed (growth, power, moisture, leaf distance). Anything else stamps.
     */
    static boolean quiet(BlockState was, BlockState now) {
        if (was.getBlock() != now.getBlock()) return false;
        if (was.getBlock() instanceof DoorBlock) return true;
        for (Property<?> p : was.getProperties()) {
            if (!QUIET.contains(p) && !was.getValue(p).equals(now.getValue(p))) return false;
        }
        return true;
    }

    /** Explicit invalidation for callers that need to dirty a position outside {@code LevelChunk.setBlockState}. */
    public static void mark(ServerLevel level, BlockPos pos) {
        dim(level).bumpBlock(pos.getX(), pos.getZ());
    }

    /** Current monotonic edit stamp for {@code level}; capture before scanning so concurrent edits invalidate. */
    public static long version(ServerLevel level) {
        return dim(level).latest();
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

    /**
     * Unique chunk keys covering inclusive bounds {@code {minX, minY, minZ, maxX, maxY, maxZ}} plus {@code margin}
     * blocks round them: 1 for a room's walls, 2 for a house, whose walk also tries the far side of each door.
     */
    public static long[] chunksOf(int[] bounds, int margin) {
        if (bounds == null || bounds.length < 6) return new long[0];
        int minCx = (bounds[0] - margin) >> 4, maxCx = (bounds[3] + margin) >> 4;
        int minCz = (bounds[2] - margin) >> 4, maxCz = (bounds[5] + margin) >> 4;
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
        return d != null && d.clean(chunks, sinceVersion);
    }

    /** True iff no chunk in {@code [minCx..maxCx] x [minCz..maxCz]} has changed since {@code sinceVersion}. */
    public static boolean unchangedBox(ServerLevel level, int minCx, int minCz, int maxCx, int maxCz, long sinceVersion) {
        if (sinceVersion <= 0) return false;
        Dim d = DIMS.get(level.dimension());
        return d != null && d.cleanBox(minCx, minCz, maxCx, maxCz, sinceVersion);
    }

    /** True iff the chunk holding {@code pos} has not changed since {@code sinceVersion}. */
    public static boolean unchangedChunk(ServerLevel level, BlockPos pos, long sinceVersion) {
        return unchanged(level, new long[] {ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4)}, sinceVersion);
    }

    private static Dim dim(ServerLevel level) {
        return DIMS.computeIfAbsent(level.dimension(), k -> new Dim());
    }
}
