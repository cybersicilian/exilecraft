package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.district.WoodlotPlan;
import com.cybersicilian.exile_command.compat.CoreStores;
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
    static final int MAX_LOGS = 256;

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
        private boolean chopped;

        Job(BlockPos stump, List<BlockPos> logs, String species, BlockPos stores) {
            this.stump = stump;
            this.logs = logs;
            this.species = species;
            this.stores = stores;
        }

        @Override
        BlockPos at() { return stump; }

        @Override
        Stroke stroke(ServerLevel level, net.minecraft.world.entity.PathfinderMob hand) {
            for (BlockPos log : logs) {
                if (!level.getBlockState(log).is(BlockTags.LOGS)) continue;
                made(new net.minecraft.world.item.ItemStack(level.getBlockState(log).getBlock().asItem()));
                level.destroyBlock(log, true, hand);
                chopped = true;
                return Stroke.MORE;
            }
            if (chopped && units == 0) units = 1;      // the tree is down
            return Stroke.NONE;
        }

        @Override
        boolean settled(ServerLevel level) {
            return !level.getBlockState(stump).isAir() || replant(level, stump, species, stores);
        }
    }

    /** The grown trees standing in the woodlot (its ground, for the unloaded yield, D10). */
    static long grown(ServerLevel level, Districts.District lot) {
        List<WoodlotPlan.Tree> trees = new ArrayList<>();
        scan(level, lot, BlockPos.ZERO, trees, new HashMap<>());
        return trees.stream().filter(WoodlotPlan.Tree::grown).count();
    }

    /** The next tree the woodlot's plan fells, for a woodcutter of trade level {@code level} at {@code from}. */
    static Optional<DistrictJob> next(ServerLevel level, Districts.District lot, int tradeLevel, BlockPos from, BlockPos stores) {
        List<WoodlotPlan.Tree> trees = new ArrayList<>();
        Map<WoodlotPlan.Tree, Job> jobs = new HashMap<>();
        scan(level, lot, stores, trees, jobs);
        return WoodlotPlan.fell(trees, tradeLevel, from.getX(), from.getZ()).stream().<DistrictJob>map(jobs::get).findFirst();
    }

    /** Reads the woodlot's trees (young ones as saplings) into {@code trees}, with a felling job for each grown one. */
    private static void scan(ServerLevel level, Districts.District lot, BlockPos stores, List<WoodlotPlan.Tree> trees,
                             Map<WoodlotPlan.Tree, Job> jobs) {
        Set<BlockPos> seen = new HashSet<>();
        lot.cells.forEach((x, z) -> {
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
            if (seen.contains(base) || !level.getBlockState(base.below()).is(BlockTags.DIRT)) return;
            List<BlockPos> logs = new ArrayList<>();
            boolean grew = trunk(level, base, logs);
            seen.addAll(logs);
            if (!grew) return;
            String species = BuiltInRegistries.BLOCK.getKey(level.getBlockState(base).getBlock()).toString();
            WoodlotPlan.Tree t = new WoodlotPlan.Tree(base.getX(), base.getY(), base.getZ(), species, logs.size());
            trees.add(t);
            logs.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed());
            // the species peg (#2466): every grown tree is felled, and its stump replanted with the pegged sapling
            String replant = lot.peg().isEmpty() ? species : lot.peg().replace("_sapling", "_log");
            jobs.put(t, new Job(base, logs, replant, stores));
        });
    }

    /** Follows the logs joined to {@code base} into {@code logs}; true if leaves that grew there touch them. */
    private static boolean trunk(ServerLevel level, BlockPos base, List<BlockPos> logs) {
        Set<BlockPos> visited = new HashSet<>(Set.of(base));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(base));
        boolean grew = false;
        while (!open.isEmpty() && logs.size() < MAX_LOGS) {
            BlockPos p = open.poll();
            logs.add(p);
            for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                BlockState s = level.getBlockState(n);
                if (s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT)) grew = true;
                if (s.is(BlockTags.LOGS) && n.getY() >= base.getY() && visited.add(n.immutable())) open.add(n.immutable());
            }
        }
        return grew;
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
        if (yard.isPresent() && !CoreStores.take(level, yard.get().at(), Hauler.NEAR_STORES, s -> s.is(sapling), 1).isEmpty()) return true;
        return !CoreStores.take(level, stores, Hauler.STORES, s -> s.is(sapling), 1).isEmpty();
    }
}
