package com.cybersicilian.exile_core.multiblock;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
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

    /** Starts watching a controller with the given reach (blocks, any axis); idempotent. */
    static void track(ServerLevel level, BlockPos controller, int reach) {
        TRACKED.computeIfAbsent(level.dimension(), k -> new HashMap<>()).put(controller.asLong(), reach);
        schedule(level, controller);
    }

    static void untrack(ServerLevel level, BlockPos controller) {
        Map<Long, Integer> m = TRACKED.get(level.dimension());
        if (m != null) m.remove(controller.asLong());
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
        for (Map.Entry<Long, Integer> t : tracked.entrySet()) {
            BlockPos c = BlockPos.of(t.getKey());
            int r = t.getValue();
            if (Math.abs(p.getX() - c.getX()) <= r && Math.abs(p.getY() - c.getY()) <= r && Math.abs(p.getZ() - c.getZ()) <= r) schedule(sl, c);
        }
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
    }
}
