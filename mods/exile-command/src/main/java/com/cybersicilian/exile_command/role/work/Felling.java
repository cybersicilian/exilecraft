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
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A woodlot's trees as the world shows them (D2, #2444). A tree is a trunk of logs standing on soil with leaves that
 * grew there (not persistent): a log wall a player built has none, so it is never felled. Saplings are young trees.
 * {@link WoodlotPlan} picks which grown ones come down.
 */
final class Felling {
    /** Most logs one tree is followed through. */
    static final int MAX_LOGS = 256;

    private Felling() {}

    /** One tree to fell: its stump, its logs top first, its species (the log's id). */
    record Job(BlockPos stump, List<BlockPos> logs, String species) {}

    /** The next tree the woodlot's plan fells, for a woodcutter of trade level {@code level} at {@code from}. */
    static Optional<Job> next(ServerLevel level, Districts.District lot, int tradeLevel, BlockPos from) {
        List<WoodlotPlan.Tree> trees = new ArrayList<>();
        Map<WoodlotPlan.Tree, Job> jobs = new HashMap<>();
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
            logs.sort(Comparator.comparingInt(BlockPos::getY).reversed());
            jobs.put(t, new Job(base, logs, species));
        });
        return WoodlotPlan.fell(trees, tradeLevel, from.getX(), from.getZ()).stream().map(jobs::get).findFirst();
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

    /** A container standing on the district's ground holding something {@code wanted}: where its tool is kept. */
    static Optional<BlockPos> toolbox(ServerLevel level, Districts.District d, Predicate<ItemStack> wanted) {
        BlockPos[] found = {null};
        d.cells.forEach((x, z) -> {
            if (found[0] != null) return;
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).below();
            IItemHandler h = level.getBlockEntity(p) == null ? null : level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
            if (h == null) return;
            for (int i = 0; i < h.getSlots(); i++) {
                if (wanted.test(h.getStackInSlot(i))) {
                    found[0] = p.immutable();
                    return;
                }
            }
        });
        return Optional.ofNullable(found[0]);
    }

    /** Takes one {@code wanted} item out of the container at {@code at}; empty if it has none now. */
    static ItemStack take(ServerLevel level, BlockPos at, Predicate<ItemStack> wanted) {
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
        if (h == null) return ItemStack.EMPTY;
        for (int i = 0; i < h.getSlots(); i++) {
            if (wanted.test(h.getStackInSlot(i))) return h.extractItem(i, 1, false);
        }
        return ItemStack.EMPTY;
    }
}
