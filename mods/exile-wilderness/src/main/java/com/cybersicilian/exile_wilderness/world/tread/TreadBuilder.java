package com.cybersicilian.exile_wilderness.world.tread;

import com.cybersicilian.exile_wilderness.world.sea.Fathom;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Installs each road point at most once when its real floor is available. */
public final class TreadBuilder {
    private static final int EVERY = 20, BATCH = 32, LAMP_INTERVAL = 16;
    private static final Map<ServerLevel, Cursor> CURSORS = new WeakHashMap<>();
    private TreadBuilder() {}
    public static void onServerStopped() { CURSORS.clear(); }
    private static final class Cursor { int road, point; }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Fathom.LEVEL)) return;
        if (level.players().isEmpty()) { CURSORS.remove(level); return; }
        if (level.getGameTime() % EVERY != 0) return;
        TreadRoutes ledger = TreadRoutes.get(level);
        List<TreadRoutes.Road> roads = ledger.roads();
        if (roads.isEmpty()) return;
        Cursor cursor = CURSORS.computeIfAbsent(level, ignored -> new Cursor());
        TreadFloor floor = new TreadFloor(level, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE);
        for (int count = 0; count < BATCH; count++) {
            cursor.road = Math.floorMod(cursor.road, roads.size());
            TreadRoutes.Road road = roads.get(cursor.road);
            if (cursor.point >= road.points().size()) { cursor.road++; cursor.point = 0; continue; }
            int i = cursor.point++;
            if (!ledger.installed(road, i) && install(level, floor, road.points(), i)) ledger.markInstalled(road, i);
        }
    }

    static boolean install(ServerLevel level, TreadFloor floor, List<BlockPos> path, int index) {
        BlockPos pos = path.get(index);
        FloorRoute.Point at = point(pos), before = point(path.get(Math.max(0, index - 1)));
        if (floor.check(before, at) != FloorRoute.Cell.OPEN) return false;
        BlockPos ground = pos.below();
        BlockState old = level.getBlockState(ground);
        if (!natural(old) && !old.is(Blocks.PRISMARINE_BRICKS)) return false;
        BlockPos lamp = index % LAMP_INTERVAL == 0 ? lampSite(path, pos) : null;
        if (lamp != null) {
            FloorRoute.Cell test = floor.check(point(lamp), point(lamp));
            if (test == FloorRoute.Cell.PENDING) return false;
            if (test != FloorRoute.Cell.OPEN || !level.getBlockState(lamp).is(Blocks.WATER)) lamp = null;
        }
        if (!old.is(Blocks.PRISMARINE_BRICKS)) level.setBlock(ground, Blocks.PRISMARINE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
        if (lamp != null) level.setBlock(lamp, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), Block.UPDATE_ALL);
        return true;
    }

    private static boolean natural(BlockState state) {
        return state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.MUD) || state.is(Blocks.SAND)
                || state.is(Blocks.DEEPSLATE) || state.is(Blocks.STONE) || state.is(Blocks.BASALT)
                || state.is(Blocks.SMOOTH_BASALT);
    }

    /** Never put a lamp on any part of the path, even a nearby bend at another height. */
    private static BlockPos lampSite(List<BlockPos> path, BlockPos point) {
        for (BlockPos candidate : List.of(point.east(), point.west(), point.north(), point.south())) {
            boolean onRoad = path.stream().anyMatch(p -> p.getX() == candidate.getX() && p.getZ() == candidate.getZ());
            if (!onRoad) return candidate;
        }
        return null;
    }

    private static FloorRoute.Point point(BlockPos p) { return new FloorRoute.Point(p.getX(), p.getY(), p.getZ()); }
}
