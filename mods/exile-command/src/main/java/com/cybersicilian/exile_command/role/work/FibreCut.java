package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/** A workbench may need a binding. Cut only the pack's actual fibre plants on marked ground. */
final class FibreCut extends DistrictJob {
    private static final TagKey<Block> GRASS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_tinkers", "yields_plant_fibre"));
    private static final ResourceLocation FIBRE = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "plant_fibre");
    private static final ResourceLocation BENCH = ResourceLocation.fromNamespaceAndPath("exile_core", "workbench");
    private static final int HAND = 4;

    static boolean needed(Map<Item, Integer> wanted, Map<ResourceLocation, Long> stock) {
        if (!BuiltInRegistries.ITEM.containsKey(FIBRE)) return false;
        int benches = wanted.getOrDefault(BuiltInRegistries.ITEM.get(BENCH), 0);
        return benches > 0 && Hand.count(stock, "#exile_core:cordage") + stock.getOrDefault(FIBRE, 0L) / 3 < benches;
    }

    private final Districts.District lot;
    private final List<BlockPos> stems;
    private int cursor;

    private FibreCut(Districts.District lot, List<BlockPos> stems) {
        this.lot = lot;
        this.stems = stems;
    }

    static Optional<DistrictJob> next(ServerLevel level, Districts.District lot, BlockPos from) {
        var spots = new ArrayList<BlockPos>();
        lot.cells.forEach((x, z) -> {
            if (!level.hasChunk(x >> 4, z >> 4)) return;
            var at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (plant(level, at) && !Prospecting.skip(level, lot, at)) spots.add(at);
        });
        spots.sort(Comparator.comparingDouble(from::distSqr));
        return spots.isEmpty() ? Optional.empty()
                : Optional.of(new FibreCut(lot, List.copyOf(spots.subList(0, Math.min(spots.size(), HAND)))));
    }

    private static boolean plant(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        if (!state.is(GRASS) || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                || CommonsBuilding.protectedGround(level, pos)) return false;
        return !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER
                && !CommonsBuilding.protectedGround(level, pos.above());
    }

    @Override boolean cutsFibre() { return true; }

    @Override BlockPos at() { return stems.get(Math.min(cursor, stems.size() - 1)); }

    @Override Stroke stroke(ServerLevel level, PathfinderMob hand) {
        if (harvest == null || lot.paused() || cursor == stems.size()) return Stroke.NONE;
        BlockPos p = stems.get(cursor);
        if (hand.distanceToSqr(p.getCenter()) > 16) return Stroke.WALK;
        cursor++;
        if (!lot.cells.contains(p.getX(), p.getZ()) || !plant(level, p)) return Stroke.NONE;
        var drops = Block.getDrops(level.getBlockState(p), level, p, null, hand, hand.getMainHandItem());
        if (!level.destroyBlock(p, false, hand)) return Stroke.NONE;
        FieldTrace.record(hand, "cut", p, hand.getMainHandItem(), 1);
        for (var stack : drops) {
            made(stack);
            harvest.collect(level, p, stack);
        }
        return cursor == stems.size() ? Stroke.LAST : Stroke.MORE;
    }
}
