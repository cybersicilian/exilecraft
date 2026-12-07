package com.cybersicilian.exile_core.multiblock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Wakes controllers when something near them changes: a block update within a controller's reach queues it, and at
 * the end of the level's tick each queued controller re-reads its shape once, however many blocks changed. (The slow
 * interval in {@link MultiblockControllerBlockEntity#serverTick} catches whatever raises no update.)
 */
public final class MultiblockWatcher {
    private static final Map<ResourceKey<Level>, Map<Long, Integer>> TRACKED = new HashMap<>();
    private static final Map<ResourceKey<Level>, Set<Long>> PENDING = new HashMap<>();
    /**
     * Per level, the controllers whose reach touches each chunk column (#2261: a base with many multiblocks looped them
     * all per block update). Rebuilt on the first update after a controller is tracked or dropped.
     */
    private static final Map<ResourceKey<Level>, Map<Long, List<Long>>> BY_CHUNK = new HashMap<>();

    /** Starts watching a controller with the given reach (blocks, any axis); idempotent. */
    static void track(ServerLevel level, BlockPos controller, int reach) {
        Integer was = TRACKED.computeIfAbsent(level.dimension(), k -> new HashMap<>()).put(controller.asLong(), reach);
        if (was == null || was != reach) BY_CHUNK.remove(level.dimension());
        schedule(level, controller);
    }

    static void untrack(ServerLevel level, BlockPos controller) {
        Map<Long, Integer> m = TRACKED.get(level.dimension());
        if (m != null && m.remove(controller.asLong()) != null) BY_CHUNK.remove(level.dimension());
        Set<Long> p = PENDING.get(level.dimension());
        if (p != null) p.remove(controller.asLong());
    }

    /** Queues a controller to re-read its shape at the end of this tick. */
    public static void schedule(ServerLevel level, BlockPos controller) {
        PENDING.computeIfAbsent(level.dimension(), k -> new LinkedHashSet<>()).add(controller.asLong());
    }

    @SubscribeEvent
    public void onNeighborNotify(BlockEvent.NeighborNotifyEvent e) {
        if (!(e.getLevel() instanceof ServerLevel sl)) return;
        Map<Long, Integer> tracked = TRACKED.get(sl.dimension());
        if (tracked == null || tracked.isEmpty()) return;
        BlockPos p = e.getPos();
        int x = p.getX(), y = p.getY(), z = p.getZ();
        // every block update in the level comes here: only the controllers reaching this chunk, read packed
        List<Long> near = BY_CHUNK.computeIfAbsent(sl.dimension(), k -> index(tracked)).get(ChunkPos.asLong(x >> 4, z >> 4));
        if (near == null) return;
        for (long c : near) {
            int r = tracked.getOrDefault(c, -1);
            if (Math.abs(x - BlockPos.getX(c)) <= r && Math.abs(y - BlockPos.getY(c)) <= r && Math.abs(z - BlockPos.getZ(c)) <= r) {
                schedule(sl, BlockPos.of(c));
            }
        }
    }

    private static Map<Long, List<Long>> index(Map<Long, Integer> tracked) {
        Map<Long, List<Long>> out = new HashMap<>();
        tracked.forEach((c, r) -> {
            int x = BlockPos.getX(c), z = BlockPos.getZ(c);
            for (int cx = (x - r) >> 4; cx <= (x + r) >> 4; cx++) {
                for (int cz = (z - r) >> 4; cz <= (z + r) >> 4; cz++) out.computeIfAbsent(ChunkPos.asLong(cx, cz), k -> new ArrayList<>(1)).add(c);
            }
        });
        return out;
    }

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel sl)) return;
        Set<Long> keys = PENDING.remove(sl.dimension());
        if (keys == null) return;
        for (long k : keys) {
            BlockPos pos = BlockPos.of(k);
            if (sl.isLoaded(pos) && sl.getBlockEntity(pos) instanceof MultiblockControllerBlockEntity be) be.recheck();
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent e) {
        TRACKED.clear();
        PENDING.clear();
        BY_CHUNK.clear();
    }
}
