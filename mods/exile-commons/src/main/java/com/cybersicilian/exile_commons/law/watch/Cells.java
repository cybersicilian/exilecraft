package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Where a town keeps prisoners (docs/crime/watch.md § The cell): its {@link RoomType#CELL}, else its
 * {@link RoomType#GUARDHOUSE}. A town with neither has no "Come along": its stops settle by coin, goods or talk. Found
 * by the town's doors in loaded ground, typed by the rules alone (no judge, so the answer is the same every time), and
 * kept a few minutes per town.
 */
final class Cells {
    /** A place to hold someone: its open blocks as a box, a free floor spot inside, and its doors' lower halves. */
    record Cell(RoomType type, BlockPos inside, BlockPos min, BlockPos max, List<BlockPos> doors) {}

    private record Found(Optional<Cell> cell, long at) {}

    /** How long a town's answer is kept, in ticks. */
    static final int KEEP_TICKS = 6000;
    /** Blocks above and below the town's centre searched for doors. */
    static final int Y_SPAN = 48;
    /** The largest room filled while looking: a guardhouse's size; a cell is far smaller. */
    static final int SCAN_VOLUME = 512;

    private static final Map<UUID, Found> FOUND = new HashMap<>();

    private Cells() {}

    /** The town's cell (or guardhouse), if it has one in loaded ground. */
    static Optional<Cell> find(ServerLevel level, SettlementData.Town town) {
        if (!town.dimension.equals(level.dimension().location().toString())) return Optional.empty();
        long now = level.getGameTime();
        Found f = FOUND.get(town.settlement.id);
        if (f != null && now - f.at < KEEP_TICKS && f.cell.map(c -> standing(level, c)).orElse(true)) return f.cell;
        Optional<Cell> cell = scan(level, town);
        FOUND.put(town.settlement.id, new Found(cell, now));
        return cell;
    }

    /** Forgets every town's answer (a server stopped; a test built a cell). */
    static void forget() {
        FOUND.clear();
    }

    /** The cell's first door is still a door. */
    private static boolean standing(ServerLevel level, Cell c) {
        return !c.doors.isEmpty() && level.getBlockState(c.doors.get(0)).getBlock() instanceof DoorBlock;
    }

    private static Optional<Cell> scan(ServerLevel level, SettlementData.Town town) {
        LevelBlockGrid grid = new LevelBlockGrid(level);
        Set<Pos> visited = new HashSet<>();
        Cell guardhouse = null;
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (BlockPos door : doors(level, town)) {
            for (int[] side : sides) {
                Pos seed = new Pos(door.getX() + side[0], door.getY(), door.getZ() + side[1]);
                if (visited.contains(seed) || grid.kind(seed.x(), seed.y(), seed.z()) != BlockGrid.Kind.OPEN) continue;
                RoomScan.Room room = RoomScan.scan(grid, seed, SCAN_VOLUME);
                visited.addAll(room.interior());
                if (!room.enclosed() || room.interior().isEmpty()) continue;
                RoomType type = RoomTypeRules.classify(RoomSummaries.of(level, room)).best();
                // A Prison Block is a Cell and a Barracks a Guardhouse to the watch (#3198).
                if (type.is(RoomType.CELL)) return cell(level, type, room);
                if (type.is(RoomType.GUARDHOUSE) && guardhouse == null) guardhouse = cell(level, type, room).orElse(null);
            }
        }
        return Optional.ofNullable(guardhouse);
    }

    /** Lower halves of the doors in the town's loaded ground, nearest its centre first. */
    private static List<BlockPos> doors(ServerLevel level, SettlementData.Town town) {
        int r = SettlementData.TOWN_RADIUS;
        BlockPos c = town.center;
        int minY = Math.max(level.getMinBuildHeight(), c.getY() - Y_SPAN);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, c.getY() + Y_SPAN);
        List<BlockPos> out = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int cx = (c.getX() - r) >> 4; cx <= (c.getX() + r) >> 4; cx++) {
            for (int cz = (c.getZ() - r) >> 4; cz <= (c.getZ() + r) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                var chunk = level.getChunk(cx, cz);
                for (int sy = level.getSectionIndex(minY); sy <= level.getSectionIndex(maxY); sy++) {
                    var section = chunk.getSection(sy);
                    if (section.hasOnlyAir() || !section.maybeHas(s -> s.getBlock() instanceof DoorBlock)) continue;
                    int y0 = level.getSectionYFromSectionIndex(sy) << 4;
                    for (int x = cx << 4; x <= (cx << 4) + 15; x++)
                        for (int z = cz << 4; z <= (cz << 4) + 15; z++)
                            for (int y = Math.max(minY, y0); y <= Math.min(maxY, y0 + 15); y++) {
                                var state = chunk.getBlockState(at.set(x, y, z));
                                if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                                        && town.contains(level, at)) out.add(at.immutable());
                            }
                }
            }
        }
        out.sort(Comparator.comparingDouble(p -> p.distSqr(c)));
        return out;
    }

    private static Optional<Cell> cell(ServerLevel level, RoomType type, RoomScan.Room room) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (Pos p : room.interior()) {
            minX = Math.min(minX, p.x());
            minY = Math.min(minY, p.y());
            minZ = Math.min(minZ, p.z());
            maxX = Math.max(maxX, p.x());
            maxY = Math.max(maxY, p.y());
            maxZ = Math.max(maxZ, p.z());
        }
        Set<BlockPos> doors = new LinkedHashSet<>();
        for (Pos d : room.doors()) {
            BlockPos p = new BlockPos(d.x(), d.y(), d.z());
            if (level.getBlockState(p).getBlock() instanceof DoorBlock) doors.add(Locks.key(level, p));
        }
        Optional<BlockPos> inside = floor(level, room.interior());
        if (doors.isEmpty() || inside.isEmpty()) return Optional.empty();
        return Optional.of(new Cell(type, inside.get(), new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ),
                List.copyOf(doors)));
    }

    /** A free spot to stand: air with air above, on the lowest floor, nearest the middle. */
    private static Optional<BlockPos> floor(ServerLevel level, Set<Pos> interior) {
        double x = interior.stream().mapToInt(Pos::x).average().orElse(0);
        double z = interior.stream().mapToInt(Pos::z).average().orElse(0);
        return interior.stream()
                .filter(p -> interior.contains(p.offset(0, 1, 0)) && !interior.contains(p.offset(0, -1, 0)))
                .map(p -> new BlockPos(p.x(), p.y(), p.z()))
                .filter(p -> level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir())
                .min(Comparator.<BlockPos>comparingInt(BlockPos::getY)
                        .thenComparingDouble(p -> (p.getX() - x) * (p.getX() - x) + (p.getZ() - z) * (p.getZ() - z)));
    }
}
