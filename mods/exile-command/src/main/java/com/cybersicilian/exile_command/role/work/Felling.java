package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.district.WoodlotPlan;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * A woodlot's trees as the world shows them (D2, #2444). A tree is a trunk of logs standing on soil with leaves that
 * grew there (not persistent): a log wall a player built has none, so it is never felled. Saplings are young trees.
 * {@link WoodlotPlan} picks which grown ones come down.
 */
final class Felling {
    /** Most logs one tree is followed through. */
    static final int MAX_LOGS = WoodlotPlan.Cut.MAX_LOGS;

    private Felling() {}

    /**
     * One tree to fell: its stump, its logs top first, its species (the log's id). A stroke takes the highest log
     * left; when none is, a sapling goes on the stump, or the job owes one until there is a sapling to plant.
     */
    static final class Job extends DistrictJob {
        final BlockPos stump;
        final List<BlockPos> logs;
        final String species;
        private final BlockPos stores;
        private final Districts.District lot;
        private boolean chopped;
        private int cursor;

        Job(Districts.District lot, BlockPos stump, List<BlockPos> logs, String species, BlockPos stores) {
            this.lot = lot;
            this.stump = stump;
            this.logs = logs;
            this.species = species;
            this.stores = stores;
        }

        /** Only this surveyed tree survives a shift change. Never expand a cut to newly placed neighbours. */
        private void save(ServerLevel level, int next) {
            lot.cut(new WoodlotPlan.Cut(stump.asLong(), species,
                    logs.subList(next, logs.size()).stream().map(BlockPos::asLong).toList()));
            CommonsDistricts.changed(level);
        }

        @Override
        BlockPos at() { return stump; }

        @Override
        Stroke stroke(ServerLevel level, net.minecraft.world.entity.PathfinderMob hand) {
            if (!lot.cells.contains(stump.getX(), stump.getZ()) || protectedGround(level, stump)) return Stroke.NONE;
            for (int index = cursor; index < logs.size(); index++) {
                BlockPos log = logs.get(index);
                if (!lot.cells.contains(log.getX(), log.getZ())) continue;
                if (!level.hasChunkAt(log)) return Stroke.NONE;
                var state = level.getBlockState(log);
                if (!state.is(BlockTags.LOGS) || state.hasBlockEntity() || protectedGround(level, log)
                        || !species.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())) continue;
                if (harvest == null) {
                    if (!level.destroyBlock(log, true, hand)) continue;
                    made(new net.minecraft.world.item.ItemStack(state.getBlock().asItem()));
                } else {
                    var drops = net.minecraft.world.level.block.Block.getDrops(state, level, log, null, hand, hand.getMainHandItem());
                    if (!level.destroyBlock(log, false, hand)) continue;
                    for (var stack : drops) {
                        made(stack);
                        harvest.collect(level, stump, stack);
                    }
                }
                chopped = true;
                cursor = index + 1;
                save(level, cursor);
                if (index + 1 == logs.size()) {
                    units = 1;
                    return Stroke.LAST;
                }
                return Stroke.MORE;
            }
            save(level, logs.size());
            if (chopped && units == 0) units = 1;      // the tree is down
            return Stroke.NONE;
        }

        @Override
        boolean settled(ServerLevel level) {
            String plant = lot.peg().isEmpty() ? species : lot.peg().replace("_sapling", "_log");
            return !lot.cells.contains(stump.getX(), stump.getZ()) || !level.hasChunkAt(stump)
                    || !level.getBlockState(stump).isAir() || protectedGround(level, stump) || replant(level, stump, plant, stores);
        }
    }

    private static boolean protectedGround(ServerLevel level, BlockPos log) {
        return net.neoforged.fml.ModList.get().isLoaded("exile_commons")
                && com.cybersicilian.exile_command.compat.CommonsBuilding.protectedGround(level, log);
    }

    /** The grown trees standing in the woodlot (its ground, for the unloaded yield, D10). */
    static long grown(ServerLevel level, Districts.District lot) {
        List<WoodlotPlan.Tree> trees = new ArrayList<>();
        scan(level, lot, BlockPos.ZERO, trees, new HashMap<>());
        return trees.stream().filter(WoodlotPlan.Tree::grown).count();
    }

    /** The next tree the woodlot's plan fells, for a woodcutter of trade level {@code level} at {@code from}. */
    static Optional<DistrictJob> next(ServerLevel level, Districts.District lot, int tradeLevel, BlockPos from, BlockPos stores) {
        return next(level, lot, tradeLevel, from, stores, Set.of());
    }

    /** Requested species win over a nearer tree. A seed or an oversized tree still stands. */
    static Optional<DistrictJob> next(ServerLevel level, Districts.District lot, int tradeLevel, BlockPos from, BlockPos stores,
                                      Set<String> requested) {
        for (var cut : lot.cuts()) {
            BlockPos stump = BlockPos.of(cut.stump());
            if (!lot.cells.contains(stump.getX(), stump.getZ())) {
                lot.cut(new WoodlotPlan.Cut(cut.stump(), cut.species(), List.of()));
                CommonsDistricts.changed(level);
                continue;
            }
            if (!level.hasChunkAt(stump) || protectedGround(level, stump) || DistrictHand.claimed(lot, stump)) continue;
            List<BlockPos> left = cut.logs().stream().map(BlockPos::of)
                    .filter(p -> lot.cells.contains(p.getX(), p.getZ()) && p.getY() >= stump.getY()
                            && p.getY() - stump.getY() <= MAX_LOGS).toList();
            if (left.stream().allMatch(level::hasChunkAt)) return Optional.of(new Job(lot, stump, left, cut.species(), stores));
        }
        if (lot.cuts().size() >= 32) return Optional.empty();
        List<WoodlotPlan.Tree> trees = new ArrayList<>();
        Map<WoodlotPlan.Tree, Job> jobs = new HashMap<>();
        scan(level, lot, stores, trees, jobs);
        return WoodlotPlan.fell(trees, tradeLevel, from.getX(), from.getZ(), requested).stream().map(jobs::get)
                .filter(j -> !DistrictHand.claimed(lot, j.stump)).map(DistrictJob.class::cast).findFirst();
    }

    /** Reads the woodlot's trees (young ones as saplings) into {@code trees}, with a felling job for each grown one. */
    private static void scan(ServerLevel level, Districts.District lot, BlockPos stores, List<WoodlotPlan.Tree> trees,
                             Map<WoodlotPlan.Tree, Job> jobs) {
        Set<BlockPos> seen = new HashSet<>();
        lot.cells.forEach((x, z) -> {
            if (!level.hasChunk(x >> 4, z >> 4)) return;
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            BlockState at = level.getBlockState(ground);
            if (at.is(BlockTags.SAPLINGS)) {
                String id = BuiltInRegistries.BLOCK.getKey(at.getBlock()).toString().replace("_sapling", "_log");
                trees.add(new WoodlotPlan.Tree(x, ground.getY(), z, id, 0));
                return;
            }
            BlockPos base = ground.below();
            if (!level.getBlockState(base).is(BlockTags.LOGS)) return;
            while (level.getBlockState(base.below()).is(BlockTags.LOGS)) base = base.below();
            if (seen.contains(base) || !level.getBlockState(base.below()).is(BlockTags.DIRT) || protectedGround(level, base)) return;
            List<BlockPos> logs = new ArrayList<>();
            boolean grew = trunk(level, lot, base, logs);
            seen.addAll(logs);
            if (!grew) return;
            String species = BuiltInRegistries.BLOCK.getKey(level.getBlockState(base).getBlock()).toString();
            WoodlotPlan.Tree t = new WoodlotPlan.Tree(base.getX(), base.getY(), base.getZ(), species, logs.size());
            trees.add(t);
            logs.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed());
            jobs.put(t, new Job(lot, base, logs, species, stores));
        });
    }

    /** Follows the logs joined to {@code base} into {@code logs}; true if leaves that grew there touch them. */
    private static boolean trunk(ServerLevel level, Districts.District lot, BlockPos base, List<BlockPos> logs) {
        Set<BlockPos> visited = new HashSet<>(Set.of(base));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(base));
        boolean grew = false;
        while (!open.isEmpty() && logs.size() < MAX_LOGS) {
            BlockPos p = open.poll();
            logs.add(p);
            for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                if (!level.hasChunkAt(n)) continue;
                BlockState s = level.getBlockState(n);
                if (s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT)) grew = true;
                if (s.is(level.getBlockState(base).getBlock()) && n.getY() >= base.getY() && visited.add(n.immutable())
                        && lot.cells.contains(n.getX(), n.getZ()) && !s.hasBlockEntity() && !protectedGround(level, n))
                    open.add(n.immutable());
            }
        }
        return grew && open.isEmpty();
    }

    /** The sapling a log's species grows from ("oak_log" to "oak_sapling"), if there is one. */
    static Optional<Item> sapling(String species) {
        ResourceLocation id = ResourceLocation.tryParse(species.replace("_log", "_sapling"));
        Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR || !(item instanceof BlockItem) ? Optional.empty() : Optional.of(item);
    }

    /**
     * Plants a sapling of the species on the stump's spot: one lying near (fallen from the leaves), else one from the
     * yard or the stores round {@code stores}. False when there is none to plant or it can't grow there.
     */
    static boolean replant(ServerLevel level, BlockPos stump, String species, BlockPos stores) {
        Optional<Item> sapling = sapling(species);
        if (sapling.isEmpty() || !level.getBlockState(stump).isAir()) return false;
        BlockState plant = ((BlockItem) sapling.get()).getBlock().defaultBlockState();
        if (!plant.canSurvive(level, stump)) return false;
        if (!taken(level, stump, sapling.get(), stores)) return false;
        level.setBlockAndUpdate(stump, plant);
        return true;
    }

    private static boolean taken(ServerLevel level, BlockPos stump, Item sapling, BlockPos stores) {
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(stump).inflate(8), e -> e.getItem().is(sapling))) {
            e.getItem().shrink(1);
            if (e.getItem().isEmpty()) e.discard();
            return true;
        }
        Optional<Yards.Yard> yard = Yards.of(level, stores);
        boolean civic = DistrictStock.communal(level, stores);
        if (yard.isPresent() && !DistrictStock.supplies(level, yard.get().at(), Hauler.NEAR_STORES,
                s -> s.is(sapling), 1, civic).isEmpty()) return true;
        return !DistrictStock.supplies(level, stores, Hauler.STORES, s -> s.is(sapling), 1, civic).isEmpty();
    }
}
