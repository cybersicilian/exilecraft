package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts.District;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/** Hand-pick loose stones, fallen sticks and fibre. A painted mine may also yield exposed gravel.
 * Never search unloaded ground. Recheck the actual cell before taking its real loot. */
final class Windfall extends DistrictJob {
    private static final TagKey<Block> GRASS = TagKey.create(Registries.BLOCK, ResourceLocation.parse("exile_tinkers:yields_plant_fibre"));
    private static final TagKey<Block> LOOSE = TagKey.create(Registries.BLOCK, ResourceLocation.parse("exile_tinkers:ground_clutter"));
    private static final ResourceLocation TWIGS = ResourceLocation.parse("exile_tinkers:fallen_sticks");
    private static final int LOAD = 12;
    private static final int FIBRE = 3;
    private record Spot(BlockPos pos, Block block, int rank) {
        // Each trip has a single tool. A nearby twig must never turn a cutting run into a bare-hand run.
        boolean compatible(Spot other) { return (rank == FIBRE) == (other.rank == FIBRE); }
    }
    private final District lot;
    private final List<Spot> stops;
    private int cursor;
    private final Home beyond;

    private Windfall(District lot, List<Spot> stops, Home beyond) {
        this.lot = lot;
        this.stops = stops;
        this.beyond = beyond;
    }

    static Optional<DistrictJob> outside(ServerLevel level, District d, BlockPos top, Home home, CampNeeds need) {
        var route = new ArrayList<Spot>();
        var p = outsideSpot(level, d, top, home, need);
        if (p == null) return Optional.empty();
        route.add(p);
        // Bring a first cutting blank straight home. Gather fibre in handfuls, as inside the mark.
        if (p.rank() >= 2) {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                if (x == 0 && z == 0 || route.size() >= LOAD) continue;
                var column = top.offset(x, 0, z);
                if (!level.hasChunkAt(column)) continue;
                var near = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                if (Math.abs(near.getY() - top.getY()) > 1) continue;
                var next = outsideSpot(level, d, near, home, need);
                if (next != null && p.compatible(next)) route.add(next);
            }
        }
        return Optional.of(new Windfall(d, route, home));
    }

    @javax.annotation.Nullable
    private static Spot outsideSpot(ServerLevel level, District d, BlockPos top, Home home, CampNeeds need) {
        for (var p : List.of(top, top.below())) {
            int rank = rank(level, d, p, need);
            if (rank < 0 || Prospecting.skip(level, d, p) || !Prospecting.free(level, home, p) || !safe(level, p)) continue;
            return new Spot(p, level.getBlockState(p).getBlock(), rank);
        }
        return null;
    }

    /** A single dry, exposed natural outcrop. Never tunnel or leave a second step outside a mine. */
    static boolean face(ServerLevel level, District d, BlockPos p, Home home) {
        if (Prospecting.skip(level, d, p) || !Prospecting.free(level, home, p)
                || !level.getBlockState(p).is(Blocks.STONE) || !level.getBlockState(p.above()).isAir()
                || !level.getBlockState(p.below()).is(Blocks.STONE) || !Mining.safeFace(level, p)) return false;
        int stone = 0;
        boolean exit = false;
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var near = p.relative(dir);
            if (!level.hasChunkAt(near)) return false;
            if (level.getBlockState(near).is(Blocks.STONE)) stone++;
            if (level.getBlockState(near).isAir() && level.getBlockState(near.above()).isAir()
                    && level.getBlockState(near.below()).isSolidRender(level, near.below())) exit = true;
        }
        return stone >= 2 && exit;
    }

    /** A trip may visit a few faces of the same outcrop. Never walk a staircase down through the rock. */
    static DistrictJob rock(ServerLevel level, District d, BlockPos p, Home home, long needed) {
        var stops = new ArrayList<Spot>();
        stops.add(new Spot(p, Blocks.STONE, 0));
        for (int radius = 1; radius <= 3 && stops.size() < Math.min(LOAD, needed); radius++) {
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != radius || stops.size() >= Math.min(LOAD, needed)) continue;
                var near = p.offset(x, 0, z);
                if (level.hasChunkAt(near) && level.getBlockState(near).is(Blocks.STONE)
                        && face(level, d, near, home)) stops.add(new Spot(near, Blocks.STONE, 0));
            }
        }
        return new Windfall(d, stops, home);
    }

    static Optional<DistrictJob> next(ServerLevel level, District lot, BlockPos from, CampNeeds need) {
        if (!need.gather() || lot.paused()) return Optional.empty();
        var found = new ArrayList<Spot>();
        lot.cells.forEach((x, z) -> {
            if (!level.hasChunk(x >> 4, z >> 4)) return;
            var surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            for (var pos : List.of(surface, surface.below())) {
                int rank = rank(level, lot, pos, need);
                if (rank < 0 || Prospecting.skip(level, lot, pos) || !safe(level, pos)) continue;
                found.add(new Spot(pos, level.getBlockState(pos).getBlock(), rank));
                break;
            }
        });
        if (found.isEmpty()) return Optional.empty();
        found.sort(Comparator.comparingInt(Spot::rank).thenComparingDouble(s -> s.pos().distSqr(from)));
        // Bring the first stone back before wandering the entire forest in search of grass.
        var first = found.getFirst();
        var route = found.stream().filter(first::compatible).filter(s -> s.rank() == first.rank() || s.pos().distSqr(first.pos()) < 81)
                .sorted(Comparator.comparingDouble(s -> s.pos().distSqr(first.pos()))).limit(LOAD).toList();
        return Optional.of(new Windfall(lot, route, null));
    }

    private static int rank(ServerLevel level, District lot, BlockPos p, CampNeeds needs) {
        var state = level.getBlockState(p);
        if (state.is(LOOSE)) {
            var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (key.equals(TWIGS)) return needs.sticks() ? 2 : -1;
            boolean edge = CampNeeds.EDGES.contains(key.toString());
            if (edge && needs.hard()) return 0;
            return needs.hammer() ? 1 : -1;
        }
        if (lot.kind == DistrictKind.MINE && needs.hard() && state.is(Blocks.GRAVEL)
                && level.getBlockState(p.above()).isAir() && Mining.safeFace(level, p)) return 1;
        if (!needs.fibre() && !needs.grain() || !state.is(GRASS)) return -1;
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != DoubleBlockHalf.LOWER ? -1 : FIBRE;
    }

    private static boolean safe(ServerLevel l, BlockPos p) {
        var state = l.getBlockState(p);
        return !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && !CommonsBuilding.protectedGround(l, p)
                && (!state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || !CommonsBuilding.protectedGround(l, p.above()));
    }

    @Override BlockPos at() { return stops.get(Math.min(cursor, stops.size() - 1)).pos(); }

    @Override boolean cutsFibre() { return stops.getFirst().rank() == FIBRE; }

    @Override boolean wearsTool() { return stops.getFirst().block() == Blocks.STONE; }

    @Override Stroke stroke(ServerLevel level, PathfinderMob hand) {
        if (harvest == null || lot.paused()) return Stroke.NONE;
        while (cursor < stops.size()) {
            var spot = stops.get(cursor++);
            var p = spot.pos();
            if (!level.hasChunkAt(p) || !safe(level, p) || !level.getBlockState(p).is(spot.block())) continue;
            if (beyond == null ? !lot.cells.contains(p.getX(), p.getZ())
                    : !CommonsBuilding.scouting(level, beyond.town()) || !Prospecting.free(level, beyond, p)) continue;
            if (wearsTool() && (!face(level, lot, p, beyond)
                    || !hand.getMainHandItem().isCorrectToolForDrops(level.getBlockState(p)))) continue;
            if (spot.block() == Blocks.GRAVEL && (!Mining.safeFace(level, p) || !level.getBlockState(p.above()).isAir())) continue;
            if (hand.distanceToSqr(p.getCenter()) > 16) {
                cursor--;
                return Stroke.WALK;
            }
            var held = hand.getMainHandItem();
            var tool = wearsTool() || cutsFibre() && CampNeeds.cutter(held) ? held : ItemStack.EMPTY;
            var drops = Block.getDrops(level.getBlockState(p), level, p, null, hand, tool);
            if (!level.destroyBlock(p, false, hand)) continue;
            if (cutsFibre()) FieldTrace.record(hand, "cut", p, tool, 1);
            for (var stack : drops) {
                made(stack);
                harvest.collect(level, p, stack);
            }
            units++;
            return cursor < stops.size() ? Stroke.MORE : Stroke.LAST;
        }
        return Stroke.NONE;
    }
}
