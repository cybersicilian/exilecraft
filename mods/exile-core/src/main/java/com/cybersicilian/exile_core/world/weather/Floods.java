package com.cybersicilian.exile_core.world.weather;

import com.cybersicilian.exile.rules.weather.Flood;
import com.cybersicilian.exile_core.ExileCore;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;

/**
 * Flash floods ({@link Flood} has the rules). Around each player, every {@link Flood.Config#cellSize} square of land in
 * a {@code #exile_core:floods} biome (rivers, swamps) soaks while heavy rain falls on it. Once soaked enough its water
 * rises a block, then another: new water source blocks spread from the river's surface out over its banks and into
 * low ground and houses, a layer at a time, never more than {@link Flood.Config#maxBlocks}. Every block placed is
 * saved, and when the storm has been gone long enough exactly those blocks drain, so the river returns to its banks.
 */
public final class Floods {
    public static final TagKey<Biome> FLOODS =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "floods"));
    /** Ticks between flood updates. */
    static final int PERIOD = 100;
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    private Floods() {}

    static void tick(ServerLevel level) {
        if (level.getGameTime() % PERIOD != 0) return;
        Flood.Config c = WeatherTable.rules().flood();
        WeatherSaved data = WeatherSaved.get(level);
        LongOpenHashSet near = new LongOpenHashSet();
        for (ServerPlayer p : level.players()) {
            int pcx = Math.floorDiv(p.getBlockX(), c.cellSize()), pcz = Math.floorDiv(p.getBlockZ(), c.cellSize());
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) near.add(WeatherSaved.key(pcx + dx, pcz + dz));
        }
        // Cells with a flood standing are updated even with nobody near, so they always drain.
        near.addAll(data.floods.keySet());
        for (LongIterator it = near.iterator(); it.hasNext(); ) {
            long key = it.next();
            if (update(level, data, key, c)) data.setDirty();
        }
        data.floods.long2ObjectEntrySet().removeIf(e -> !e.getValue().active() && e.getValue().soak <= 0);
    }

    /** One cell's update; true when its saved state changed. */
    static boolean update(ServerLevel level, WeatherSaved data, long key, Flood.Config c) {
        int x0 = WeatherSaved.keyX(key) * c.cellSize(), z0 = WeatherSaved.keyZ(key) * c.cellSize();
        BlockPos centre = new BlockPos(x0 + c.cellSize() / 2, 0, z0 + c.cellSize() / 2);
        WeatherSaved.FloodCell cell = data.floods.get(key);
        if (cell == null && !level.getBiome(centre.atY(level.getSeaLevel())).is(FLOODS)) return false;
        if (!level.isLoaded(centre)) return false;
        boolean pouring = Sky.pouring(level, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, centre));
        if (cell == null) {
            if (!pouring) return false;
            cell = new WeatherSaved.FloodCell();
            data.floods.put(key, cell);
        }
        long now = level.getGameTime();
        cell.soak = Flood.soak(c, cell.soak, PERIOD, pouring);
        if (pouring) cell.lastPour = now;
        if (cell.rise > 0 && Flood.recedes(c, now, cell.lastPour)) {
            drain(level, cell);
            WeatherEvents.fire(WeatherEvents.Kind.FLOOD_RECEDES, level, centre.atY(cell.base), 0);
            cell.soak = 0;
            return true;
        }
        int want = WeatherTable.rules().floodOn() ? Flood.rise(c, cell.soak) : 0;
        if (want > cell.rise) {
            if (cell.base == Integer.MIN_VALUE) cell.base = waterLevel(level, x0, z0, c.cellSize());
            if (cell.base == Integer.MIN_VALUE) return true;
            for (int r = cell.rise + 1; r <= want; r++) fill(level, cell, x0, z0, c, cell.base + r);
            cell.rise = want;
            WeatherEvents.fire(WeatherEvents.Kind.FLOOD_RISES, level, centre.atY(cell.base), want);
        }
        return true;
    }

    /** The commonest surface level of open water in the cell, or MIN_VALUE when it has none. */
    static int waterLevel(ServerLevel level, int x0, int z0, int size) {
        Int2IntOpenHashMap counts = new Int2IntOpenHashMap();
        for (int x = x0; x < x0 + size; x += 2) {
            for (int z = z0; z < z0 + size; z += 2) {
                BlockPos top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, new BlockPos(x, 0, z)).below();
                FluidState f = level.getFluidState(top);
                if (f.is(FluidTags.WATER) && f.isSource()) counts.addTo(top.getY(), 1);
            }
        }
        int best = Integer.MIN_VALUE, most = 0;
        for (Int2IntOpenHashMap.Entry e : counts.int2IntEntrySet()) {
            if (e.getIntValue() > most) {
                most = e.getIntValue();
                best = e.getIntKey();
            }
        }
        return best;
    }

    /**
     * Raises the water to stand at {@code y}: from every water block one below, spreads new sources sideways into open
     * space at {@code y}, within the cell (and a margin of half a cell, so a flood crosses cell edges), up to the cap.
     */
    static void fill(ServerLevel level, WeatherSaved.FloodCell cell, int x0, int z0, Flood.Config c, int y) {
        int margin = c.cellSize() / 2;
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongOpenHashSet seen = new LongOpenHashSet();
        for (int x = x0; x < x0 + c.cellSize(); x++) {
            for (int z = z0; z < z0 + c.cellSize(); z++) {
                BlockPos below = new BlockPos(x, y - 1, z);
                if (isWater(level, below) && open(level, below.above())) {
                    long p = below.above().asLong();
                    if (seen.add(p)) queue.enqueue(p);
                }
            }
        }
        while (!queue.isEmpty() && cell.placed.size() < c.maxBlocks()) {
            BlockPos p = BlockPos.of(queue.dequeueLong());
            if (!level.isLoaded(p) || !open(level, p)) continue;
            level.setBlock(p, Blocks.WATER.defaultBlockState(), 3);
            cell.placed.add(p.asLong());
            for (Direction d : SIDES) {
                BlockPos n = p.relative(d);
                if (n.getX() < x0 - margin || n.getX() >= x0 + c.cellSize() + margin
                        || n.getZ() < z0 - margin || n.getZ() >= z0 + c.cellSize() + margin) continue;
                if (seen.add(n.asLong()) && open(level, n)) queue.enqueue(n.asLong());
            }
        }
    }

    /** Takes away every block of water the flood placed that is still a water source. */
    static void drain(ServerLevel level, WeatherSaved.FloodCell cell) {
        for (LongIterator it = cell.placed.iterator(); it.hasNext(); ) {
            BlockPos p = BlockPos.of(it.nextLong());
            if (!level.isLoaded(p)) continue;
            if (level.getBlockState(p).is(Blocks.WATER) && level.getFluidState(p).isSource()) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            it.remove();
        }
        if (cell.placed.isEmpty()) cell.rise = 0;
    }

    private static boolean isWater(ServerLevel level, BlockPos p) {
        FluidState f = level.getFluidState(p);
        return f.is(FluidTags.WATER);
    }

    /** Floodwater may stand here: air, flowing water, or a plant it would wash out. */
    private static boolean open(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.isAir()) return true;
        FluidState f = s.getFluidState();
        if (f.is(FluidTags.WATER)) return !f.isSource() && s.is(Blocks.WATER);
        return s.canBeReplaced() && f.isEmpty() && !s.hasBlockEntity();
    }
}
