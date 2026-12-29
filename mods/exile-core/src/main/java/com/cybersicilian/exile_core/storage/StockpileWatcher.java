package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Keeps each stockpile's size and tally live (Ian, 29 Nov 2026: "whenever it receives a block update it should
 * update dimensions"). Any block update in a stockpile's ground, from its floor to just above its cap, queues the
 * stockpile; at the end of the level's tick each queued stockpile is re-measured once, however many blocks changed.
 * A pile changing its count queues it too.
 *
 * <p>The rule (exile-rules {@link Stockpiles#liveHeight}): the ground is fixed by the corner posts; the height is the
 * clear space from the floor up to the lowest ceiling over the ground, never above the cap set when it was formed.
 * A block standing on the floor or on a stored block is stored; one with air under it is a ceiling. Blocks left
 * above a lowered stockpile stay in the world and stop counting, and players nearby are told once.
 *
 * <p>It also turns old stockpile stakes into stick posts once they load ({@link StockpileStakeBlockEntity}).
 */
public final class StockpileWatcher {
    private static final Map<ResourceKey<Level>, Set<Long>> PENDING = new HashMap<>();
    private static final Map<ResourceKey<Level>, Set<Long>> OLD_STAKES = new HashMap<>();
    private static final int TELL_RADIUS = 16;

    /** Queues a re-measure of the stockpile with a corner (or old stake) at {@code corner}. */
    public static void schedule(ServerLevel level, BlockPos corner) {
        PENDING.computeIfAbsent(level.dimension(), k -> new LinkedHashSet<>()).add(corner.asLong());
    }

    /** Queues an old stake to become a stick post on the next tick (never during chunk loading). */
    static void convertOldStake(ServerLevel level, BlockPos pos) {
        OLD_STAKES.computeIfAbsent(level.dimension(), k -> new LinkedHashSet<>()).add(pos.asLong());
    }

    /** Each level's stockpiles, kept for the block-update path (#2261); a level's data lives as long as the level. */
    private static final Map<ServerLevel, StockpileData> DATA = new java.util.WeakHashMap<>();

    @SubscribeEvent
    public void onNeighborNotify(BlockEvent.NeighborNotifyEvent e) {
        if (!(e.getLevel() instanceof ServerLevel sl)) return;
        StockpileData data = DATA.computeIfAbsent(sl, StockpileData::get);
        BlockPos p = e.getPos();
        int x = p.getX(), y = p.getY(), z = p.getZ();
        List<Stockpiles.Area> areas = data.near(x, z);
        if (areas.isEmpty()) return;
        for (Stockpiles.Area a : areas) {
            if (x < a.minX() || x > a.maxX() || z < a.minZ() || z > a.maxZ() || y < a.y()) continue;
            if (y > a.y() + Math.max(data.cap(a), a.height())) continue;
            schedule(sl, StockpileData.block(a.stakeA()));
        }
    }

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel sl)) return;
        Set<Long> old = OLD_STAKES.remove(sl.dimension());
        if (old != null) for (long k : old) convert(sl, BlockPos.of(k));
        Set<Long> keys = PENDING.remove(sl.dimension());
        if (keys == null || keys.isEmpty()) return;
        StockpileData data = StockpileData.get(sl);
        Set<Stockpiles.Area> done = new HashSet<>();
        for (long k : keys) {
            Stockpiles.Area a = data.byCorner(BlockPos.of(k));
            if (a != null && done.add(a)) recompute(sl, a);
        }
    }

    /** An old stake: unmark its stockpile (the blocks stay) and plant a stick post in its place. */
    private static void convert(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).is(StorageRegistry.STAKE.get())) return;
        StockpileData.get(level).removeByStake(pos);
        BlockState post = StockpileRegistry.STICK_POST.get().defaultBlockState();
        if (post.canSurvive(level, pos)) {
            level.setBlock(pos, post, Block.UPDATE_ALL);
        } else {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            Block.popResource(level, pos, new ItemStack(Items.STICK));
        }
    }

    /**
     * Re-measures one stockpile now: its live height, then its tally on the owning corner post. Returns the
     * stockpile as it stands afterwards (the same one if nothing changed, or if part of it is not loaded).
     */
    public static Stockpiles.Area recompute(ServerLevel level, Stockpiles.Area area) {
        StockpileData data = StockpileData.get(level);
        int cap = Math.max(1, data.cap(area));
        int w = area.maxX() - area.minX() + 1, d = area.maxZ() - area.minZ() + 1;
        int columns = w * d;
        BlockState[] sampled = new BlockState[cap * columns];
        boolean[] occupied = new boolean[cap];
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int h = cap;
        int highestStored = 0;
        for (int i = 0; i < columns; i++) {
            int x = area.minX() + i % w, z = area.minZ() + i / w;
            for (int dy = 0; dy < cap; dy++) {
                m.set(x, area.y() + dy, z);
                if (!level.isLoaded(m)) return area;   // half-loaded: measure once it is all here
                BlockState state = level.getBlockState(m);
                sampled[i * cap + dy] = state;
                occupied[dy] = StockpileService.occupied(state);
            }
            h = Math.min(h, Stockpiles.clearance(occupied, cap));
            highestStored = Math.max(highestStored, Stockpiles.storedRun(occupied));
        }
        h = Math.max(1, h);
        Stockpiles.Area now = area;
        if (h != area.height()) {
            now = area.withHeight(h);
            if (!data.replace(area, now)) return area;
        }

        if (Math.min(highestStored, area.height()) > h) {
            creak(level, now);
            // Playing the sound posts a synchronous NeoForge event. Re-read blocks after its listeners.
            sampled = null;
        }
        Map<ResourceLocation, Long> counts = new HashMap<>();
        int capacity = sampledContents(level, now, sampled, cap, w, counts, data.perCell(now));
        int used = 0;
        List<StickPostBlockEntity.TallyLine> lines = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Long> c : counts.entrySet()) {
            int n = (int) (long) c.getValue();
            used += n;
            lines.add(new StickPostBlockEntity.TallyLine(BuiltInRegistries.ITEM.get(c.getKey()), n));
        }
        lines.sort((a, b) -> a.count() != b.count() ? Integer.compare(b.count(), a.count())
                : BuiltInRegistries.ITEM.getKey(a.item()).compareTo(BuiltInRegistries.ITEM.getKey(b.item())));
        BlockPos owner = StockpileData.block(now.stakeA());
        if (level.isLoaded(owner) && level.getBlockEntity(owner) instanceof StickPostBlockEntity be) {
            be.sync(now, used, capacity, counts.size(), lines);
        } else if (level.isLoaded(owner) && level.getBlockEntity(owner)
                instanceof com.cybersicilian.exile_core.multiblock.storehouse.StorehouseControllerBlockEntity store) {
            store.tally(used, capacity, counts.size());   // a storehouse's stockpile is owned by its controller
        }
        return now;
    }

    /** Counts only the live layers. Pile entities are read when their sampled block is tallied. */
    private static int sampledContents(ServerLevel level, Stockpiles.Area area, BlockState[] sampled, int cap,
                                       int width, Map<ResourceLocation, Long> counts, int perCell) {
        int capacity = area.capacity() * perCell;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = area.y(); y <= area.topY(); y++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                for (int x = area.minX(); x <= area.maxX(); x++) {
                    if (area.isStake(x, y, z)) continue;
                    int column = (z - area.minZ()) * width + x - area.minX();
                    pos.set(x, y, z);
                    if (sampled == null && !level.isLoaded(pos)) continue;
                    BlockState state = sampled == null ? level.getBlockState(pos) : sampled[column * cap + y - area.y()];
                    StockpileService.Held held = StockpileService.held(level, pos, state);
                    if (held == null) continue;
                    counts.merge(BuiltInRegistries.ITEM.getKey(held.item()), (long) held.count(), Long::sum);
                    capacity += held.capacityChange(perCell);
                }
            }
        }
        return capacity;
    }

    private static void creak(ServerLevel level, Stockpiles.Area a) {
        double cx = (a.minX() + a.maxX() + 1) / 2.0, cz = (a.minZ() + a.maxZ() + 1) / 2.0;
        level.playSound(null, cx, a.y() + 1, cz, SoundEvents.SCAFFOLDING_BREAK, SoundSource.BLOCKS, 0.8f, 0.8f);
    }
}
