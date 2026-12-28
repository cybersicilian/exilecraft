package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.world.RoadNetwork;
import com.cybersicilian.exile_commons.world.RoadWorks;
import com.cybersicilian.exile_wilderness.world.sea.Fathom;
import com.cybersicilian.exile_wilderness.world.tread.FloorRoute;
import com.cybersicilian.exile_wilderness.world.tread.TreadFloor;
import com.cybersicilian.exile_wilderness.world.tread.TreadRoutes;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Bridges completed Tread routes to the existing Via Romana adapter and underwater signposts. */
final class TreadCharts {
    private static final int EVERY = 200;
    private TreadCharts() {}

    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Fathom.LEVEL)
                || level.players().isEmpty() || level.getGameTime() % EVERY != 0 || RoadWorks.network == RoadNetwork.NONE) return;
        TreadRoutes ledger = TreadRoutes.get(level);
        List<TreadRoutes.Road> roads = ledger.roads();
        if (roads.isEmpty()) return;
        TreadRoutes.Road road = roads.get((int) Math.floorMod(level.getGameTime() / EVERY, roads.size()));
        if (!ledger.built(road)) return;
        String from = ledger.stations().getOrDefault(road.from().asLong(), "Tread Waystation");
        String to = ledger.stations().getOrDefault(road.to().asLong(), "Tread Waystation");
        Optional<BlockPos> a = sign(level, ledger, road, true, from);
        Optional<BlockPos> b = sign(level, ledger, road, false, to);
        if (a.isEmpty() || b.isEmpty()) return;
        List<BlockPos> points = road.points();
        BlockPos start = points.get(0), end = points.get(points.size() - 1);
        // Re-read Via Romana's own graph after reload, rather than trusting a second saved 'charted' flag.
        if (RoadWorks.network.chartedBetween(level, start, end, 2).isPresent()) return;
        RoadWorks.network.chart(level, points, new RoadNetwork.End(from, a.get()), new RoadNetwork.End(to, b.get()));
    }

    private static Optional<BlockPos> sign(ServerLevel level, TreadRoutes ledger, TreadRoutes.Road road,
                                            boolean first, String name) {
        Optional<BlockPos> saved = ledger.sign(road, first);
        if (saved.isPresent()) {
            BlockPos at = saved.get();
            if (!level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) return Optional.empty();
            return level.getBlockEntity(at) instanceof SignBlockEntity ? saved : Optional.empty();
        }
        List<BlockPos> path = road.points();
        BlockPos end = first ? path.get(0) : path.get(path.size() - 1);
        TreadFloor floor = new TreadFloor(level, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE);
        for (BlockPos at : List.of(end.east(2), end.west(2), end.north(2), end.south(2))) {
            if (!level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) return Optional.empty();
            if (path.stream().anyMatch(p -> p.getX() == at.getX() && p.getZ() == at.getZ())) continue;
            if (level.getBlockEntity(at) instanceof SignBlockEntity existing
                    && existing.getFrontText().getMessage(1, false).getString().equals(name)) {
                ledger.rememberSign(road, first, at); // recover if the chunk saved before the route ledger
                return Optional.of(at);
            }
            FloorRoute.Point p = new FloorRoute.Point(at.getX(), at.getY(), at.getZ());
            FloorRoute.Cell cell = floor.check(p, p);
            if (cell == FloorRoute.Cell.PENDING) return Optional.empty();
            if (cell != FloorRoute.Cell.OPEN || !level.getBlockState(at).is(Blocks.WATER)) continue;
            level.setBlock(at, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true), Block.UPDATE_ALL);
            if (!(level.getBlockEntity(at) instanceof SignBlockEntity sign)) return Optional.empty();
            sign.setText(sign.getFrontText().setMessage(1, Component.literal(name)), true);
            sign.setChanged();
            ledger.rememberSign(road, first, at);
            return Optional.of(at);
        }
        return Optional.empty();
    }
}
