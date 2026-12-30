package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.district.FieldPlan;
import com.cybersicilian.exile_command.compat.CoreWork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A field's work as the world shows it (D3, #2445): {@link FieldPlan} reads each cell and orders a round. A farmer
 * tills bare soil and sows it in the same stroke, sows empty farmland, and harvests ripe crops, keeping one seed to
 * resow the cell and putting the rest in the field's out crate (else on the ground for the haulers). The crop is "as
 * planted": the field's commonest crop when there is seed for it in the field's container, else any crop seed there
 * that is in season. Out of season the field lies fallow. Dry cells are not irrigated. A seed packet pinned by the
 * plot replants a harvested cell from its line and pays the seed (#2713); every seed sown carries its genes.
 */
final class Farming {
    private Farming() {}

    /** A crop's seed: an item that plants a crop block. */
    static boolean seed(ItemStack s) {
        return s.getItem() instanceof BlockItem b && b.getBlock() instanceof CropBlock;
    }

    /** The next round of the field for a farmer at {@code from}; empty when nothing needs doing. */
    static Optional<DistrictJob> next(ServerLevel level, Districts.District field, BlockPos from) {
        return next(level, field, from, false);
    }

    static Optional<DistrictJob> next(ServerLevel level, Districts.District field, BlockPos from, boolean civic) {
        Predicate<ItemStack> sow = sowing(level, field, civic);
        boolean sowable = DistrictStock.find(level, field, sow, civic).isPresent();
        List<FieldPlan.Cell> cells = new ArrayList<>();
        field.cells.forEach((x, z) -> cells.add(new FieldPlan.Cell(x, z, ground(level, spot(level, x, z)))));
        List<FieldPlan.Cell> round = FieldPlan.round(cells, sowable, from.getX(), from.getZ());
        return round.isEmpty() ? Optional.empty() : Optional.of(new Round(level, field, round, sow));
    }

    /** Where a cell's crop stands (the farmland under it is one below). */
    static BlockPos spot(ServerLevel level, int x, int z) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
    }

    static FieldPlan.Ground ground(ServerLevel level, BlockPos spot) {
        BlockState at = level.getBlockState(spot), under = level.getBlockState(spot.below());
        if (at.getBlock() instanceof CropBlock crop) return crop.isMaxAge(at) ? FieldPlan.Ground.RIPE : FieldPlan.Ground.GROWING;
        if (!at.isAir()) return FieldPlan.Ground.OTHER;
        if (under.is(Blocks.FARMLAND)) return FieldPlan.Ground.TILLED;
        if (under.is(Blocks.DIRT) || under.is(Blocks.GRASS_BLOCK) || under.is(Blocks.DIRT_PATH)) return FieldPlan.Ground.BARE;
        return FieldPlan.Ground.OTHER;
    }

    /** The crop the field's peg keeps (#2466), if it has one. */
    static Optional<Item> pegged(Districts.District field) {
        if (field.peg().isEmpty()) return Optional.empty();
        return Optional.ofNullable(net.minecraft.resources.ResourceLocation.tryParse(field.peg()))
                .flatMap(net.minecraft.core.registries.BuiltInRegistries.ITEM::getOptional);
    }

    /** The seed this field sows now: its commonest crop's if the field keeps any, else any crop seed in season. */
    private static Predicate<ItemStack> sowing(ServerLevel level, Districts.District field, boolean civic) {
        Map<Block, Integer> planted = new HashMap<>();
        field.cells.forEach((x, z) -> {
            BlockState s = level.getBlockState(spot(level, x, z));
            if (s.getBlock() instanceof CropBlock) planted.merge(s.getBlock(), 1, Integer::sum);
        });
        int[] m = field.cells.middle();
        BlockPos mid = spot(level, m[0], m[1]);
        Predicate<ItemStack> inSeason = s -> seed(s) && CoreWork.inSeason(level, mid, ((BlockItem) s.getItem()).getBlock().defaultBlockState());
        Optional<Item> pegged = pegged(field);
        if (pegged.isPresent()) return s -> s.is(pegged.get()) && inSeason.test(s);    // the crop peg (#2466): only that crop
        Optional<Block> commonest = planted.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
        if (commonest.isPresent()) {
            Item own = commonest.get().asItem();
            Predicate<ItemStack> same = s -> s.is(own) && inSeason.test(s);
            if (DistrictStock.find(level, field, same, civic).isPresent()) return same;
        }
        return inSeason;
    }

    /** One round: the cells in walking order, each done by what it shows when the farmer reaches it. */
    static final class Round extends DistrictJob {
        private final Districts.District field;
        private final List<FieldPlan.Cell> cells;
        private final List<BlockPos> spots;
        private final Predicate<ItemStack> sow;
        private int next;

        Round(ServerLevel level, Districts.District field, List<FieldPlan.Cell> cells, Predicate<ItemStack> sow) {
            this.field = field;
            this.cells = cells;
            this.spots = cells.stream().map(c -> spot(level, c.x(), c.z())).toList();
            this.sow = sow;
        }

        /** The next cell's spot, as it stood when the round was planned. */
        @Override
        BlockPos at() {
            return spots.get(Math.min(next, spots.size() - 1));
        }

        @Override
        Stroke stroke(ServerLevel level, PathfinderMob hand) {
            if (next >= cells.size()) return Stroke.NONE;
            FieldPlan.Cell c = cells.get(next++);
            boolean worked = work(level, spot(level, c.x(), c.z()));
            if (next >= cells.size()) return worked ? Stroke.LAST : Stroke.NONE;
            return worked ? Stroke.MORE : stroke(level, hand);
        }

        private boolean work(ServerLevel level, BlockPos spot) {
            boolean sowable = DistrictStock.find(level, field, sow, harvest != null).isPresent();
            Optional<FieldPlan.Act> act = FieldPlan.act(ground(level, spot), sowable);
            if (act.isEmpty()) return false;
            switch (act.get()) {
                case TILL -> {
                    level.setBlockAndUpdate(spot.below(), Blocks.FARMLAND.defaultBlockState());
                    sowFromStock(level, spot);
                }
                case SOW -> sowFromStock(level, spot);
                case HARVEST -> harvest(level, spot);
            }
            return true;
        }

        private void sowFromStock(ServerLevel level, BlockPos spot) {
            Optional<BlockPos> box = DistrictStock.find(level, field, sow, harvest != null);
            if (box.isEmpty()) return;
            ItemStack seed = DistrictStock.take(level, box.get(), sow);
            if (!(seed.getItem() instanceof BlockItem b) || plant(level, spot, b.getBlock(), seed)) return;
            DistrictStock.output(level, DistrictStock.outCrate(level, field), spot, seed);   // it didn't take: the seed isn't lost
        }

        /**
         * A ripe crop cut and its cell resown. A seed packet pinned by the plot (#2713) pays the seed of its line, as it
         * does for a player's harvest, and every drop goes out; else one seed of the drops resows it, in season.
         */
        private void harvest(ServerLevel level, BlockPos spot) {
            BlockState ripe = level.getBlockState(spot);
            Item seedItem = ripe.getBlock().getCloneItemStack(level, spot, ripe).getItem();
            List<ItemStack> drops = new ArrayList<>(Block.getDrops(ripe, level, spot, null));
            if (!level.removeBlock(spot, false)) return;
            boolean keeps = pegged(field).map(seedItem::equals).orElse(true);   // a crop peg turns the field over to its crop
            boolean resown = keeps && CoreWork.plantPinned(level, spot, ripe.getBlock().defaultBlockState(), seedItem);
            for (ItemStack d : drops) {
                if (!resown && keeps && d.is(seedItem) && CoreWork.inSeason(level, spot, ripe.getBlock().defaultBlockState())
                        && plant(level, spot, ripe.getBlock(), d.copyWithCount(1))) {
                    d.shrink(1);
                    resown = true;
                }
            }
            Optional<BlockPos> out = harvest == null ? DistrictStock.outCrate(level, field) : Optional.empty();
            units++;
            for (ItemStack d : drops) {
                made(d);
                if (d.isEmpty()) continue;
                if (harvest != null) harvest.collect(level, spot, d);
                else DistrictStock.output(level, out, spot, d);
            }
            if (!resown) sowFromStock(level, spot);
        }

        /** Plants {@code crop} at {@code spot} from {@code seed}, whose genes the crop then carries; false when it can't stand there. */
        private static boolean plant(ServerLevel level, BlockPos spot, Block crop, ItemStack seed) {
            BlockState s = crop.defaultBlockState();
            if (!level.getBlockState(spot).isAir() || !s.canSurvive(level, spot)) return false;
            if (!level.setBlockAndUpdate(spot, s)) return false;
            CoreWork.planted(level, spot, s, seed);
            return true;
        }
    }
}
