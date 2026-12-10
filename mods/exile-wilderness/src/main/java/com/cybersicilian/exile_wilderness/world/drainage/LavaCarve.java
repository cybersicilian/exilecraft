package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.block.StreamWaterBlock;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.LavaChannel;
import com.cybersicilian.exile_wilderness.geo.drainage.LavaConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.SpillPlan;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cuts one chunk's share of the lava streams into the land, after the water (docs/worldgen.md § Lava). Per column:
 * <ul>
 *   <li>lava runs at its planned top (on low levees where the ground is a block or two lower, falling in where it is
 *   lower still), as running lava (StreamLavaBlock) turned downhill, at most {@code depth} deep on a basalt bed with
 *   magma in patches; with more than tunnel_cover blocks over it, it runs in a lava tube with headroom;</li>
 *   <li>where it steps down, the upper lava spills over the lower as a sheet thinning two levels a block, as lava
 *   spreads, or falls as a curtain ({@link SpillPlan} with a drop of two), so nothing moves when the chunk wakes;</li>
 *   <li>its sides and floor are sealed with crust (basalt, blackstone, obsidian against water), so it never spills;
 *   a column beside planned water is crust instead of lava, so lava never touches a stream;</li>
 *   <li>its front (the crust reaches) is a tongue or lobe of cooled rock, lumpy, obsidian toward water;</li>
 *   <li>within {@code scorch} blocks of the lava, plants and trees are burnt away (lava sets fire to what grows
 *   near it) and the ground is scorched: basalt at the brink, coarse dirt past it.</li>
 * </ul>
 * A column holding anything built is left alone, as the water's carving leaves it.
 */
final class LavaCarve {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    /** How far over its ground lava stands at its planned top, on levees; ground lower than that it falls into. */
    private static final int FILL = 2;
    /** Overworld lava thins two levels a block as it spreads. */
    private static final int DROP = 2;

    private LavaCarve() {
    }

    static int chunk(WorldGenLevel level, ChunkPos chunk, LavaChannel.Painted painted, Channel.Columns water,
                     DrainageConfig drainage, LavaConfig config) {
        Channel.Columns lava = painted.lava();
        Channel.Columns crust = painted.crust();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        LongOpenHashSet molten = new LongOpenHashSet();
        LongOpenHashSet surface = new LongOpenHashSet();
        Long2ByteOpenHashMap headings = new Long2ByteOpenHashMap();
        int floorY = level.getMinBuildHeight() + 6;
        int columns = 0;
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = chunk.getMinBlockX() + dx;
                int z = chunk.getMinBlockZ() + dz;
                int k = lava.index(x, z);
                boolean flowing = lava.level[k] != DrainagePlan.DRY;
                boolean front = crust.level[k] != DrainagePlan.DRY;
                if (flowing && !byWater(water, x, z)) {
                    if (melt(level, x, z, lava.level[k], Math.min(config.depth(), Math.max(1, lava.depth[k])), lava.flow[k],
                            drainage, floorY, molten, surface, headings, m)) {
                        columns++;
                    }
                } else if (flowing || front) {
                    columns += cool(level, x, z, water, m) ? 1 : 0;
                } else if (lava.off[k] > 0 && lava.off[k] <= config.scorch()) {
                    scorch(level, x, z, lava.off[k], m);
                }
            }
        }
        for (long p : molten) {
            byte h = headings.getOrDefault(p, (byte) -1);
            level.setBlock(m.set(p), h < 0 ? Blocks.LAVA.defaultBlockState()
                    : WildBlocks.STREAM_LAVA.get().defaultBlockState().setValue(StreamWaterBlock.FLOW, (int) h), 2);
        }
        for (long p : molten) {
            for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN}) {
                long n = BlockPos.offset(p, d);
                if (molten.contains(n) || d != Direction.DOWN && planned(lava, BlockPos.getX(n), BlockPos.getZ(n))) {
                    continue;
                }
                seal(level, m.set(n), at, d == Direction.DOWN ? 1 : 8);
            }
        }
        spill(level, chunk, lava, surface, m, at);
        return columns;
    }

    /** Lays one column's lava; false where it can't (under water, or something built). */
    private static boolean melt(WorldGenLevel level, int x, int z, int lvl, int depth, byte heading, DrainageConfig drainage,
                                int floorY, LongOpenHashSet molten, LongOpenHashSet surface, Long2ByteOpenHashMap headings,
                                BlockPos.MutableBlockPos m) {
        Carve.Ground g = Carve.Ground.read(level, x, z, m);
        if (g.wet()) {
            return false;
        }
        int top = g.top();
        int lavaTop = top >= lvl - FILL ? lvl : top;
        int bed = Math.max(floorY, Math.min(top + 1, lavaTop - depth + 1));
        boolean tube = top - lavaTop > drainage.tunnelCover();
        int ceiling = tube ? lavaTop + drainage.headroom() : top + 2;
        for (int y = bed - 1; y <= ceiling; y++) {
            if (!Carve.natural(level.getBlockState(m.set(x, y, z)))) {
                return false;
            }
        }
        for (int y = bed; y <= lavaTop; y++) {
            long p = BlockPos.asLong(x, y, z);
            molten.add(p);
            if (heading >= 0) {
                headings.put(p, heading);
            }
        }
        surface.add(BlockPos.asLong(x, lavaTop, z));
        for (int y = lavaTop + 1; y <= ceiling; y++) {
            BlockState s = level.getBlockState(m.set(x, y, z));
            if (y <= top || (s.canBeReplaced() || Carve.growth(s)) && s.getFluidState().isEmpty()) {
                level.setBlock(m, tube ? Blocks.CAVE_AIR.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            }
        }
        if (!tube) {
            Carve.fell(level, x, ceiling + 1, z, m);
        }
        BlockState floor = level.getBlockState(m.set(x, bed - 1, z));
        if (!floor.isAir() && floor.getFluidState().isEmpty()) {
            level.setBlock(m, unit(x, z, 0x1A80) < 0.25 ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.BASALT.defaultBlockState(), 2);
        }
        return true;
    }

    /** A column of the cooled front, or lava kept off water: its top two blocks cooled rock, lumpy, plants burnt off. */
    private static boolean cool(WorldGenLevel level, int x, int z, Channel.Columns water, BlockPos.MutableBlockPos m) {
        Carve.Ground g = Carve.Ground.read(level, x, z, m);
        if (g.wet()) {
            return false;
        }
        int top = g.top();
        for (int y = top - 1; y <= top + 1; y++) {
            if (!Carve.natural(level.getBlockState(m.set(x, y, z)))) {
                return false;
            }
        }
        Carve.fell(level, x, top + 1, z, m);
        boolean quench = byWater(water, x, z, 3);
        for (int y = top - 1; y <= top; y++) {
            level.setBlock(m.set(x, y, z), crust(x, y, z, quench), 2);
        }
        if (unit(x, z, 0x1A81) < 0.3 && level.getBlockState(m.set(x, top + 1, z)).isAir()) {
            level.setBlock(m, crust(x, top + 1, z, quench), 2); // a lump on the cooled skin
        }
        return true;
    }

    /** Burns what grows within reach of the lava and scorches the ground: basalt at the brink, coarse dirt past it. */
    private static void scorch(WorldGenLevel level, int x, int z, int off, BlockPos.MutableBlockPos m) {
        Carve.Ground g = Carve.Ground.read(level, x, z, m);
        if (g.wet()) {
            return;
        }
        int top = g.top();
        Carve.fell(level, x, top + 1, z, m);
        BlockState over = level.getBlockState(m.set(x, top + 1, z));
        if (over.is(BlockTags.SNOW) || over.is(Blocks.SNOW)) {
            level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
        }
        BlockState s = level.getBlockState(m.set(x, top, z));
        if (!Carve.natural(s) || !s.getFluidState().isEmpty()) {
            return;
        }
        if (off <= 1 && !s.is(BlockTags.SAND)) {
            level.setBlock(m, crust(x, top, z, false), 2);
        } else if (s.is(BlockTags.DIRT) || s.is(BlockTags.SNOW)) {
            boolean burnt = off <= 2 || unit(x, z, 0x1A82) < 0.5;
            if (burnt) {
                level.setBlock(m, Blocks.COARSE_DIRT.defaultBlockState(), 2);
            }
        }
    }

    /**
     * Where lava steps down, sheets of flowing lava over the lower lava (6, 4, 2) or a falling curtain, each side
     * sealed; laid only where the lava stands where the plan put it.
     */
    private static void spill(WorldGenLevel level, ChunkPos chunk, Channel.Columns lava, LongOpenHashSet surface,
                              BlockPos.MutableBlockPos m, BlockPos.MutableBlockPos at) {
        SpillPlan sheet = SpillPlan.of(lava, DROP);
        LongOpenHashSet spilt = new LongOpenHashSet();
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = chunk.getMinBlockX() + dx;
                int z = chunk.getMinBlockZ() + dz;
                int k = lava.index(x, z);
                int a = sheet.amount()[k];
                int top = lava.level[k];
                if (a == 0 || !surface.contains(BlockPos.asLong(x, top, z))
                        || !level.getFluidState(m.set(x, top, z)).is(FluidTags.LAVA)) {
                    continue;
                }
                int heading = Math.max(0, lava.flow[k]);
                if (a < SpillPlan.FALL) {
                    put(level, m.set(x, top + 1, z), running(8 - a, heading), spilt);
                    continue;
                }
                int up = sheet.from()[k];
                for (int y = top + 1; y < up; y++) {
                    if (!put(level, m.set(x, y, z), running(8, heading), spilt)) {
                        break;
                    }
                }
                put(level, m.set(x, up, z), running(DROP, heading), spilt);
            }
        }
        for (long p : spilt) {
            for (Direction d : SIDES) {
                long n = BlockPos.offset(p, d);
                if (!planned(lava, BlockPos.getX(n), BlockPos.getZ(n))) {
                    seal(level, m.set(n), at, 8);
                }
            }
        }
    }

    private static BlockState running(int liquidLevel, int heading) {
        return WildBlocks.STREAM_LAVA.get().defaultBlockState().setValue(LiquidBlock.LEVEL, liquidLevel)
                .setValue(StreamWaterBlock.FLOW, heading);
    }

    private static boolean put(WorldGenLevel level, BlockPos.MutableBlockPos m, BlockState state, LongOpenHashSet placed) {
        BlockState s = level.getBlockState(m);
        if (!s.isAir() && !(s.canBeReplaced() && s.getFluidState().isEmpty())) {
            return false;
        }
        level.setBlock(m, state, 2);
        placed.add(m.asLong());
        return true;
    }

    /**
     * Seals an open block (air, a plant, another fluid) beside lava with crust, obsidian where it was water, and up
     * to deepest open blocks under it, so the seal stands on the ground.
     */
    private static void seal(WorldGenLevel level, BlockPos.MutableBlockPos m, BlockPos.MutableBlockPos at, int deepest) {
        BlockState s = level.getBlockState(m);
        if (s.getFluidState().is(FluidTags.LAVA) || !open(s)) {
            return;
        }
        boolean wet = s.getFluidState().is(FluidTags.WATER);
        level.setBlock(m, wet ? Blocks.OBSIDIAN.defaultBlockState() : crust(m.getX(), m.getY(), m.getZ(), false), 2);
        for (int y = m.getY() - 1, i = 0; i < deepest - 1 && open(level.getBlockState(at.set(m.getX(), y, m.getZ()))); y--, i++) {
            level.setBlock(at, crust(at.getX(), y, at.getZ(), false), 2);
        }
    }

    private static boolean open(BlockState s) {
        return s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty();
    }

    /** Cooled lava: basalt mostly, blackstone and smooth basalt in patches, obsidian where water quenched it. */
    private static BlockState crust(int x, int y, int z, boolean quenched) {
        double r = Seeded.unit(Seeded.hash3(0, x, y, z, 0x1A83));
        if (quenched && r < 0.45) {
            return Blocks.OBSIDIAN.defaultBlockState();
        }
        double patch = unit(x >> 2, z >> 2, 0x1A84);
        if (patch < 0.25) {
            return Blocks.BLACKSTONE.defaultBlockState();
        }
        return r < 0.2 ? Blocks.SMOOTH_BASALT.defaultBlockState() : Blocks.BASALT.defaultBlockState();
    }

    private static double unit(int x, int z, int salt) {
        return Seeded.unit(Seeded.hash(0, x, z, salt));
    }

    private static boolean planned(Channel.Columns lava, int x, int z) {
        int k = lava.index(x, z);
        return k >= 0 && lava.level[k] != DrainagePlan.DRY;
    }

    /** True where planned water runs in this column or a side neighbour: lava there is crust instead. */
    private static boolean byWater(Channel.Columns water, int x, int z) {
        return byWater(water, x, z, 1);
    }

    private static boolean byWater(Channel.Columns water, int x, int z, int reach) {
        for (int dz = -reach; dz <= reach; dz++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int k = water.index(x + dx, z + dz);
                if (k >= 0 && (water.level[k] != DrainagePlan.DRY || water.lake[k] != DrainagePlan.DRY)) {
                    return true;
                }
            }
        }
        return false;
    }
}
