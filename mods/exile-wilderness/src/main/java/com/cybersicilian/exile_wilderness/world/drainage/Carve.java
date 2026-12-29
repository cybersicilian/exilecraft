package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.SpillPlan;
import com.cybersicilian.exile_wilderness.block.CoppiceStoolBlock;
import com.cybersicilian.exile_wilderness.block.StreamWaterBlock;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.Tags;

/**
 * Cuts one chunk's share of the plan into the land, last of all its features, so it sees the land as it finally
 * stands. Per column, from the plan (Channel.Columns) and the ground as it is:
 * <ul>
 *   <li>a lake fills its basin's low ground with still water up to its top;</li>
 *   <li>a stream runs at its planned top (on low levees where the ground is a block or two lower; where it is lower
 *   still, level with it, so the stream falls in), as running water
 *   (StreamWaterBlock) turned the way the plan runs; with no more than
 *   tunnel_cover blocks over that, the ground is cut open above it, deeper than that it runs in a tunnel with
 *   headroom; a river (catchment of river_area or more) is cut open however deep, a gorge through high ground rather
 *   than a tunnel under it (#3192); under standing water it only deepens the bed;</li>
 *   <li>water is never left against open air or another fluid off the plan: such a neighbour is sealed with the
 *   local ground (a low levee down to the ground under it), so nothing spills when the chunk wakes. Where a stream
 *   steps down to a lower reach, the upper water spills over the lower as a sloping sheet or falls as a curtain
 *   ({@link Spill}).</li>
 * </ul>
 * A column holding anything built ({@code #exile_wilderness:built}) is left alone; everything else is land and is cut. First {@link LakeShores} raises the land
 * past a lake that is lower than its water into a sloped rim; then {@link Banks} slopes the land beside open streams
 * down to them, and {@link Shores} dresses the shores: bars, islands, grit and plants.
 */
final class Carve {
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    /** How far over its ground a stream stands at its planned top, on levees; ground lower than that it falls into. */
    private static final int FILL = 2;

    private Carve() {
    }

    /**
     * The ground a column stands on: its top solid block, and whether water or ice stands over it. Plants are not
     * ground, the ones that can't be replaced (flowers, saplings, coppice stools) included: read as ground, a shore was
     * heaped out of them and a stream left them hanging over its water.
     */
    record Ground(int top, boolean wet) {
        static Ground read(WorldGenLevel level, int x, int z, BlockPos.MutableBlockPos m) {
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
            int floor = level.getMinBuildHeight();
            boolean wet = false;
            while (y > floor) {
                BlockState s = level.getBlockState(m.set(x, y, z));
                boolean water = s.getFluidState().is(FluidTags.WATER) || s.is(BlockTags.ICE);
                if (!water && !growth(s) && !s.canBeReplaced()) {
                    break;
                }
                wet |= water;
                y--;
            }
            return new Ground(y, wet);
        }
    }

    /** What one chunk will change, gathered before anything is set so the seals know the whole of it. */
    private static final class Work {
        final LongOpenHashSet water = new LongOpenHashSet();
        final LongOpenHashSet open = new LongOpenHashSet();
        final LongOpenHashSet buried = new LongOpenHashSet();
        final LongOpenHashSet surface = new LongOpenHashSet();
        final LongOpenHashSet beds = new LongOpenHashSet();
        /** Trunk blocks cleared over a cut, whose branches and leaves go after them ({@link Crowns}). */
        final LongOpenHashSet felled = new LongOpenHashSet();
        /** The stream's heading at each of its water blocks; water not here (a lake, a pond's fill) is still. */
        final Long2ByteOpenHashMap headings = new Long2ByteOpenHashMap();

        boolean holds(long p) {
            return water.contains(p) || open.contains(p) || buried.contains(p);
        }
    }

    static int chunk(WorldGenLevel level, ChunkPos chunk, Channel.Columns cols, DrainagePlan plan) {
        DrainageConfig config = plan.config();
        int floorY = level.getMinBuildHeight() + 6;
        int shored = LakeShores.raise(level, chunk, cols); // first, so the rims are sloped ground rather than seals
        Work work = new Work();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int columns = 0;
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = chunk.getMinBlockX() + dx;
                int z = chunk.getMinBlockZ() + dz;
                int k = cols.index(x, z);
                if (cols.level[k] == DrainagePlan.DRY && cols.lake[k] == DrainagePlan.DRY) {
                    continue;
                }
                float catchment = cols.owner[k] < 0 ? 0 : plan.catchment(cols.owner[k]);
                if (column(level, x, z, cols.level[k], Math.max(1, cols.depth[k]), cols.lake[k], cols.flow[k], catchment,
                        config, floorY, work, m)) {
                    columns++;
                }
            }
        }
        SpillPlan sheet = SpillPlan.of(cols);
        if (columns == 0) { // water just past the chunk may still slope and dress its banks
            int cut = Banks.slope(level, chunk, cols, config);
            Shores.dress(level, chunk, cols, sheet);
            return shored + cut;
        }
        letForeignWaterIn(level, cols, work, m);
        for (long p : work.water) { // a trunk standing in the water goes with it, or it stands as a pole in the stream
            byte heading = work.headings.getOrDefault(p, (byte) -1);
            level.setBlock(m.set(p), heading < 0 ? WATER
                    : WildBlocks.STREAM_WATER.get().defaultBlockState().setValue(StreamWaterBlock.FLOW, (int) heading), 2);
        }
        for (long p : work.open) {
            if (level.getBlockState(m.set(p)).getFluidState().isEmpty()) {
                level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        Crowns.fell(level, work.felled, m); // a felled trunk's crown, so none hangs over the water
        for (long p : work.buried) {
            if (level.getBlockState(m.set(p)).getFluidState().isEmpty()) {
                level.setBlock(m, Blocks.CAVE_AIR.defaultBlockState(), 2);
            }
        }
        seal(level, cols, work, m);
        stepDown(level, cols, work, m);
        lay(level, work, m);
        freeze(level, work, m);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        LongOpenHashSet spilt = new LongOpenHashSet();
        Spill.place(level, chunk, cols, sheet,
                p -> work.surface.contains(p) && level.getFluidState(at.set(p)).is(FluidTags.WATER), spilt::add, m);
        for (long p : spilt) { // a spill's sides get banks like the water under it, so it never runs off
            for (Direction d : SIDES) {
                long n = BlockPos.offset(p, d);
                if (!planned(cols, BlockPos.getX(n), BlockPos.getZ(n)) && open(level.getBlockState(m.set(n)))) {
                    levee(level, cols, m.set(n), at, 8);
                }
            }
        }
        fall(level, cols, work, m);
        int cut = Banks.slope(level, chunk, cols, config);
        Shores.dress(level, chunk, cols, sheet);
        return columns + shored + cut;
    }

    private static boolean column(WorldGenLevel level, int x, int z, int lvl, int depth, int lake, byte heading,
                                  float catchment, DrainageConfig config, int floorY, Work work,
                                  BlockPos.MutableBlockPos m) {
        Ground g = Ground.read(level, x, z, m);
        int top = g.top();
        boolean wet = g.wet();
        int lakeTop = lake != DrainagePlan.DRY && top < lake ? lake : Integer.MIN_VALUE;
        int waterTop = lvl == DrainagePlan.DRY ? Integer.MIN_VALUE : top >= lvl - FILL ? lvl : top;
        int bed = lvl == DrainagePlan.DRY ? top + 1 : Math.max(floorY, Math.min(top + 1, waterTop - depth + 1));
        boolean buried = lvl != DrainagePlan.DRY && !wet && lakeTop == Integer.MIN_VALUE
                && config.tunnels(catchment, top - waterTop);
        int ceiling = buried ? waterTop + config.headroom() : Math.max(top + 2, lakeTop);
        for (int y = bed; y <= ceiling; y++) {
            if (!natural(level.getBlockState(m.set(x, y, z)))) {
                return false; // a structure: leave it be
            }
        }
        if (lakeTop != Integer.MIN_VALUE) {
            for (int y = top + 1; y <= lakeTop; y++) {
                work.water.add(BlockPos.asLong(x, y, z));
            }
            wet = true;
        }
        if (lvl == DrainagePlan.DRY) {
            return lakeTop != Integer.MIN_VALUE;
        }
        if (wet) {
            for (int y = bed; y <= top; y++) { // under standing water: deepen the bed into it
                work.water.add(BlockPos.asLong(x, y, z));
            }
            return true;
        }
        for (int y = bed; y <= waterTop; y++) {
            long p = BlockPos.asLong(x, y, z);
            work.water.add(p);
            if (heading >= 0) {
                work.headings.put(p, heading);
            }
        }
        if (buried) {
            for (int y = waterTop + 1; y <= ceiling; y++) {
                work.buried.add(BlockPos.asLong(x, y, z));
            }
            return true;
        }
        for (int y = waterTop + 1; y <= top + 2; y++) {
            BlockState s = level.getBlockState(m.set(x, y, z));
            if (y <= top || (s.canBeReplaced() || growth(s)) && s.getFluidState().isEmpty()) {
                work.open.add(BlockPos.asLong(x, y, z));
            }
        }
        // A trunk rooted in the cut goes all the way up, and its branches and crown after it (Crowns), so no tree is
        // left hanging on nothing over the water. A bank's trees, rooted beside the cut, still overhang it.
        for (int y = top + 3; trunk(level.getBlockState(m.set(x, y, z))); y++) {
            work.open.add(BlockPos.asLong(x, y, z));
            work.felled.add(BlockPos.asLong(x, y, z));
        }
        work.surface.add(BlockPos.asLong(x, waterTop, z));
        work.beds.add(BlockPos.asLong(x, bed - 1, z));
        return true;
    }

    /**
     * What the carving may change: everything but what something built ({@link #built}). The old way round, a list of
     * natural ground with everything else read as a structure, left a pillar in the stream under every block it didn't
     * know: a tree, a boulder, a loose rock, then shells, a nest and another mod's clutter (Ian, 2026-12-11: "still have
     * river pillars"). A structure is what needs naming, so it is the one with the list.
     */
    static boolean natural(BlockState s) {
        return !built(s);
    }

    /**
     * Built things ({@code #exile_wilderness:built}): worked blocks (planks, bricks, glass, stairs, slabs, walls,
     * fences, doors, rails, signs, torches, chests...). A column holding one is a structure and is left standing whole.
     * Cobble and mossy stone are not on it: a boulder is made of them.
     */
    static final TagKey<Block> BUILT = TagKey.create(Registries.BLOCK, ExileWilderness.id("built"));

    private static final TagKey<Block> BRANCHES = TagKey.create(Registries.BLOCK,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dynamictrees", "branches"));
    private static final boolean LIVING_TREES = net.neoforged.fml.ModList.get().isLoaded("dynamictrees");

    // Following ordinary logs out of a river cut can fell a bridge or a house frame.
    private static boolean timber(BlockState s) {
        return LIVING_TREES && s.is(BlockTags.LOGS) && !s.is(BRANCHES) && !treeMod(s);
    }

    static boolean built(BlockState s) {
        return s.is(BUILT) || timber(s);
    }

    /**
     * Ground a seal or a bed may be made of: the land itself (boulders of cobble and base stone too), never a nest,
     * a shell or anything else some mod put on it.
     */
    static boolean earth(BlockState s) {
        return s.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES) || s.is(Tags.Blocks.STONES) || s.is(Tags.Blocks.ORES)
                || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Tags.Blocks.COBBLESTONES)
                || s.is(Tags.Blocks.SANDSTONE_BLOCKS) || s.is(BlockTags.TERRACOTTA)
                || s.is(Tags.Blocks.GRAVELS) || s.is(Tags.Blocks.SANDS) || s.is(BlockTags.DIRT) || rooty(s);
    }

    /**
     * Loose things lying on the ground ({@code #exile_wilderness:ground_dressing}): loose rocks, fallen sticks, moss
     * carpets and layers. Read as built, each left its whole column standing as a pillar in the stream.
     */
    static final TagKey<Block> DRESSING = TagKey.create(Registries.BLOCK, ExileWilderness.id("ground_dressing"));

    /**
     * What grows or lies on the ground, not part of it: logs, leaves, wild plants, loose dressing, every block of
     * Dynamic Trees and its add-ons (branches, thick trunks, roots, their leaves) but the rooty soil a tree stands in,
     * and anything low that isn't ground or built ({@link #lying}). Branches carry no log tag, so a tree read as a
     * structure and its whole column stood uncut.
     */
    static boolean growth(BlockState s) {
        return trunk(s) || s.is(BlockTags.LEAVES) || plant(s) || s.is(DRESSING)
                || lying(s);
    }

    /**
     * A small thing lying on the ground whatever mod it comes from (shells, pebbles, bones, a starfish): no fluid of its
     * own, not ground, not built, and under half a block tall or with nothing to stand on. Ground.read looks past it, so
     * a stream's top is the sand under a shell, not the shell. Mud and paths are taller than half a block.
     */
    static boolean lying(BlockState s) {
        if (s.getBlock() instanceof LiquidBlock || s.isAir() || earth(s) || built(s) || s.is(BlockTags.SNOW)
                || s.is(BlockTags.ICE)) {
            return false;
        }
        VoxelShape shape = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.5;
    }

    /** A tree's trunk or branch (a log, or Dynamic Trees' wood): never its leaves or its rooty soil. */
    static boolean trunk(BlockState s) {
        return !s.is(BlockTags.LEAVES) && (s.is(BlockTags.LOGS) ? !timber(s) : treeMod(s) && !rooty(s));
    }

    /**
     * Clears the trunk (or a tall plant's top) standing in a column from y up, so what grew on ground that was cut away
     * doesn't hang in the air.
     */
    static void fell(WorldGenLevel level, int x, int y, int z, BlockPos.MutableBlockPos m) {
        for (BlockState s; trunk(s = level.getBlockState(m.set(x, y, z))) || plant(s); y++) {
            level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** Dynamic Trees' rooty soil: ground a tree is rooted in. */
    private static boolean rooty(BlockState s) {
        return treeMod(s) && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("rooty");
    }

    /** A block of Dynamic Trees or one of its add-ons (their namespaces start dynamictrees or dt). */
    static boolean treeMod(BlockState s) {
        String ns = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace();
        return ns.startsWith("dynamictrees") || ns.startsWith("dt");
    }

    /** A wild plant standing on the ground, not part of it: flowers, saplings, cane, a coppice stool's regrowth. */
    static boolean plant(BlockState s) {
        return s.getBlock() instanceof BushBlock || s.getBlock() instanceof CoppiceStoolBlock || s.is(BlockTags.FLOWERS)
                || s.is(Blocks.SUGAR_CANE);
    }

    /** True for a column the plan carves: it is the stream's own, so it is never sealed against. */
    private static boolean planned(Channel.Columns cols, int x, int z) {
        int k = cols.index(x, z);
        return k >= 0 && (cols.level[k] != DrainagePlan.DRY || cols.lake[k] != DrainagePlan.DRY);
    }

    /** Opened air beside water the plan didn't put there (a pond, a cave pool) takes water, rather than drain it. */
    private static void letForeignWaterIn(WorldGenLevel level, Channel.Columns cols, Work work, BlockPos.MutableBlockPos m) {
        for (LongOpenHashSet set : new LongOpenHashSet[] {work.open, work.buried}) {
            for (long p : set.toLongArray()) {
                for (Direction d : Direction.values()) {
                    if (d == Direction.DOWN) {
                        continue;
                    }
                    long n = BlockPos.offset(p, d);
                    if (work.holds(n) || d != Direction.UP && planned(cols, BlockPos.getX(n), BlockPos.getZ(n))) {
                        continue;
                    }
                    if (level.getFluidState(m.set(n)).is(FluidTags.WATER)) {
                        set.remove(p);
                        work.water.add(p);
                        break;
                    }
                }
            }
        }
    }

    private static boolean open(BlockState s) {
        if (s.getFluidState().is(FluidTags.WATER)) {
            return false;
        }
        return s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty();
    }

    /** Seals the water's sides and floor against open ground and other fluids, with a levee down to the ground. */
    private static void seal(WorldGenLevel level, Channel.Columns cols, Work work, BlockPos.MutableBlockPos m) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (long p : work.water) {
            for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN}) {
                long n = BlockPos.offset(p, d);
                if (work.holds(n) || d != Direction.DOWN && planned(cols, BlockPos.getX(n), BlockPos.getZ(n))) {
                    continue;
                }
                if (open(level.getBlockState(m.set(n)))) {
                    // A stream's levee is low; a lake's runs down to the ground, so a rim a neighbouring chunk slopes
                    // (LakeShores) stands on solid ground rather than a hanging pillar.
                    levee(level, cols, m, at, work.headings.containsKey(p) ? 8 : 64);
                }
            }
        }
    }

    /**
     * A lake beside lower planned water (another lake, or a stream's reach below it) gets a levee of local ground
     * where the lower water leaves its side open, so its still water never stands as a bare wall over the lower one
     * (#2218). {@link #seal} trusts a planned neighbour to hold water as high, which holds for a lake's own columns and
     * its outlet but not for lower water. Both orders of carving are covered: this chunk's lake against open air in
     * lower water's column, and this chunk's cut above lower water against a lake carved before it.
     */
    private static void stepDown(WorldGenLevel level, Channel.Columns cols, Work work, BlockPos.MutableBlockPos m) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (long p : work.water) {
            int x = BlockPos.getX(p), y = BlockPos.getY(p), z = BlockPos.getZ(p);
            if (work.headings.containsKey(p) || y > lakeTop(cols, x, z)) {
                continue; // a stream steps down by Spill and fall; only a lake's still water is walled
            }
            for (Direction d : SIDES) {
                n.set(x + d.getStepX(), y, z + d.getStepZ());
                if (planned(cols, n.getX(), n.getZ()) && waterTop(cols, n.getX(), n.getZ()) < y
                        && open(level.getBlockState(n))) {
                    levee(level, cols, m.set(n), at, 64);
                }
            }
        }
        for (LongOpenHashSet set : new LongOpenHashSet[] {work.open, work.buried}) {
            for (long p : set) {
                int x = BlockPos.getX(p), y = BlockPos.getY(p), z = BlockPos.getZ(p);
                if (waterTop(cols, x, z) >= y || !open(level.getBlockState(m.set(x, y, z)))) {
                    continue;
                }
                for (Direction d : SIDES) {
                    int nx = x + d.getStepX(), nz = z + d.getStepZ();
                    if (y <= lakeTop(cols, nx, nz) && level.getFluidState(n.set(nx, y, nz)).is(FluidTags.WATER)) {
                        levee(level, cols, m.set(x, y, z), at, 64);
                        break;
                    }
                }
            }
        }
    }

    /** A planned lake's water top at a column, or below the world where none is planned. */
    private static int lakeTop(Channel.Columns cols, int x, int z) {
        int k = cols.index(x, z);
        return k < 0 || cols.lake[k] == DrainagePlan.DRY ? Integer.MIN_VALUE : cols.lake[k];
    }

    /** The highest water the plan puts in a column (its lake or its stream), or below the world where none. */
    private static int waterTop(Channel.Columns cols, int x, int z) {
        int k = cols.index(x, z);
        if (k < 0) {
            return Integer.MIN_VALUE;
        }
        int lvl = cols.level[k] == DrainagePlan.DRY ? Integer.MIN_VALUE : cols.level[k];
        return Math.max(lvl, lakeTop(cols, x, z));
    }

    /**
     * Fills an open block beside water with the local ground, and up to deepest open blocks under it down to the ground.
     * A stream's or spill's levee that stands {@link Buttress#POST} or more blocks over the ground beside it gets a
     * sloped bank round it ({@link Buttress}), so it never stands as a one-block pillar of dirt by a fall (Ian,
     * 2026-12-10). A lake's deep levees are left to {@link LakeShores}, which slopes its rims.
     */
    private static void levee(WorldGenLevel level, Channel.Columns cols, BlockPos.MutableBlockPos m,
                              BlockPos.MutableBlockPos at, int deepest) {
        BlockState bank = bank(level, m, at);
        level.setBlock(m, bank, 2);
        int filled = 0;
        for (int y = m.getY() - 1; filled < deepest && open(level.getBlockState(at.set(m.getX(), y, m.getZ()))); y--) {
            level.setBlock(at, bank, 2);
            filled++;
        }
        if (deepest <= Buttress.MOST && filled + 1 >= Buttress.POST) {
            Buttress.round(level, m.getX(), m.getY(), m.getZ(), filled + 1, bank,
                    (x, z) -> planned(cols, x, z), at);
        }
    }

    /** The ground a seal at pos is made of: the first natural solid block below it, grass as dirt, else stone. */
    private static BlockState bank(WorldGenLevel level, BlockPos pos, BlockPos.MutableBlockPos at) {
        for (int y = pos.getY() - 1; y > pos.getY() - 16; y--) {
            BlockState s = level.getBlockState(at.set(pos.getX(), y, pos.getZ()));
            if (s.is(BlockTags.DIRT)) {
                return Blocks.DIRT.defaultBlockState();
            }
            if (!open(s) && !s.getFluidState().is(FluidTags.WATER) && earth(s) && !growth(s)
                    && !s.is(BlockTags.ICE)) {
                return s;
            }
        }
        return pos.getY() < 0 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
    }

    /** A stream's open bed is gravel, sand where the ground is sand, with clay in patches. */
    private static void lay(WorldGenLevel level, Work work, BlockPos.MutableBlockPos m) {
        for (long p : work.beds) {
            BlockState s = level.getBlockState(m.set(p));
            if (open(s) || s.getFluidState().is(FluidTags.WATER) || !natural(s)) {
                continue;
            }
            BlockState bed;
            if (s.is(BlockTags.SAND)) {
                bed = s;
            } else if (Seeded.unit(Seeded.hash(0, m.getX() >> 2, m.getZ() >> 2, 0xC1A7)) < 0.2) {
                bed = Blocks.CLAY.defaultBlockState();
            } else {
                bed = Blocks.GRAVEL.defaultBlockState();
            }
            level.setBlock(m, bed, 2);
        }
    }

    /**
     * Water still standing against open air of its own stream once the spills are laid (where the ground falls away
     * under the plan's level) is set to flow, so it falls when the chunk wakes.
     */
    private static void fall(WorldGenLevel level, Channel.Columns cols, Work work, BlockPos.MutableBlockPos m) {
        for (long p : work.surface) {
            for (Direction d : SIDES) {
                long n = BlockPos.offset(p, d);
                if ((work.open.contains(n) || planned(cols, BlockPos.getX(n), BlockPos.getZ(n)))
                        && level.getBlockState(m.set(n)).isAir()) {
                    level.scheduleTick(m.set(p), Fluids.WATER, 2);
                    break;
                }
            }
        }
    }

    /** Open water near the surface freezes where the biome freezes its water. */
    private static void freeze(WorldGenLevel level, Work work, BlockPos.MutableBlockPos m) {
        for (long p : work.surface) {
            m.set(p);
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, m.getX(), m.getZ()) > m.getY() + 2) {
                continue;
            }
            if (level.getBiome(m).value().shouldFreeze(level, m, false)) {
                level.setBlock(m, Blocks.ICE.defaultBlockState(), 2);
            }
        }
    }
}
