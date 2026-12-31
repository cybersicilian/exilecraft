package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.FieldSupplies;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts.District;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.growth.TownGrowth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** When a woodlot is cut bare, sow spare grass seed on its turf. A later cutting gets ordinary loot. */
final class CoverCrop extends DistrictJob {
    private final District lot;
    private final BlockPos source;
    private final List<BlockPos> spots;
    private ItemStack seeds = ItemStack.EMPTY;
    private int cursor;

    private CoverCrop(District lot, BlockPos source, List<BlockPos> spots) {
        this.lot = lot;
        this.source = source;
        this.spots = spots;
    }

    static boolean plainSeed(ItemStack stack) {
        return stack.is(Items.WHEAT_SEEDS) && stack.getComponentsPatch().isEmpty();
    }

    static boolean turf(ServerLevel level, Home home, District lot, BlockPos p) {
        return lot.kind == DistrictKind.WOODLOT && !lot.paused() && lot.cells.contains(p.getX(), p.getZ())
                && !Prospecting.skip(level, lot, p) && level.hasChunkAt(p) && level.isEmptyBlock(p)
                && level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK) && level.getMaxLocalRawBrightness(p) >= 9
                && lot.plantings().stream().noneMatch(t -> t.stump() == p.asLong())
                && Prospecting.ground(level, home, p, lot) && Prospecting.ground(level, home, p.below(), lot)
                && Blocks.SHORT_GRASS.defaultBlockState().canSurvive(level, p);
    }

    static Optional<DistrictJob> next(ServerLevel level, District lot, Home home, CrewSupply supply) {
        if (!supply.camp().fibre() || lot.kind != DistrictKind.WOODLOT || lot.paused()) return Optional.empty();
        int count = FieldSupplies.cover(CampNeeds.count(supply.stock(), "minecraft:wheat_seeds"), supply.camp().meals(), 4);
        if (count == 0) return Optional.empty();
        var from = CrewDepot.tool(level, home, CoverCrop::plainSeed).orElse(null);
        if (from == null || Prospecting.skip(level, lot, from)) return Optional.empty();
        var open = new ArrayList<BlockPos>();
        lot.cells.forEach((x, z) -> {
            if (level.hasChunk(x >> 4, z >> 4)) open.add(Farming.spot(level, x, z));
        });
        var spots = open.stream().sorted(Comparator.comparingDouble(from::distSqr))
                .filter(p -> turf(level, home, lot, p)).limit(count).toList();
        return spots.isEmpty() ? Optional.empty() : Optional.of(new CoverCrop(lot, from, spots));
    }

    @Override BlockPos at() { return seeds.isEmpty() ? source : spots.get(Math.min(cursor, spots.size() - 1)); }
    @Override boolean wearsTool() { return false; }

    @Override Stroke stroke(ServerLevel level, PathfinderMob hand) {
        if (harvest == null || lot.paused() || hand.distanceToSqr(at().getCenter()) > 16
                || !CommonsBuilding.pioneering(level, harvest.home.town())) return Stroke.NONE;
        if (seeds.isEmpty()) {
            var store = CoreStores.publicStock(level, harvest.home.hall(), TownGrowth.STORES);
            long left = store.getOrDefault(BuiltInRegistries.ITEM.getKey(Items.WHEAT_SEEDS), 0L);
            int n = FieldSupplies.cover(left, CommonsBuilding.mealsNeeded(level, harvest.home.town()), spots.size());
            if (n == 0) return Stroke.NONE;
            seeds = CoreStores.takePublic(level, source, 0, CoverCrop::plainSeed, n, false);
            if (seeds.isEmpty()) return Stroke.NONE;
            harvest.pack.add(seeds);
            FieldTrace.record(hand, "seed_pickup", source, seeds, seeds.getCount());
            return Stroke.MORE;
        }
        var dest = at();
        if (!turf(level, harvest.home, lot, dest)
                || !level.setBlockAndUpdate(dest, Blocks.SHORT_GRASS.defaultBlockState())) {
            Prospecting.failed(level, lot, dest);
            return Stroke.NONE;
        }
        FieldTrace.record(hand, "sow_air_to_short_grass", dest, seeds, 1);
        if (seeds.getCount() == 1) harvest.pack.remove(seeds);
        seeds.shrink(1);
        cursor++;
        units++;
        return seeds.isEmpty() || cursor >= spots.size() ? Stroke.LAST : Stroke.MORE;
    }
}
