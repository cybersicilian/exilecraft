package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.CleanRoom;
import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_core.world.CleanRooms;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Read-only service instrument on a white concrete wall, with the room behind the wall. */
public final class FilterStation {
    private FilterStation() {}

    /** Placement needs a loaded wall and an open cell immediately behind it; it does not certify a room. */
    public static boolean valid(ServerLevel level, BlockPos root, Direction outward) {
        if (level == null || root == null || outward == null || !outward.getAxis().isHorizontal()) return false;
        BlockPos inside = root.relative(outward.getOpposite());
        if (!LoadedBlockGrid.ready(level, root) || !LoadedBlockGrid.readyAround(level, inside, 2)
                || level.isOutsideBuildHeight(inside.above(2)) || level.isOutsideBuildHeight(inside.below(2))) return false;
        if (!level.getBlockState(root).is(Blocks.WHITE_CONCRETE)) return false;
        return new LevelBlockGrid(level).kind(inside.getX(), inside.getY(), inside.getZ()) == BlockGrid.Kind.OPEN;
    }

    /** A fresh bounded observation, or null if placement or any necessary chunk is unavailable.
     * Pressure is inferred only as an enclosure check; no physical pressure sensor exists here. */
    record Snapshot(String label,int volume,int filters,boolean ready) {}
    public static String read(ServerLevel level,BlockPos root,Direction outward) {
        var s=sample(level,root,outward);
        return s==null?null:s.label();
    }
    static Snapshot sample(ServerLevel level, BlockPos root, Direction outward) {
        if (!valid(level, root, outward)) return null;
        BlockPos inside = root.relative(outward.getOpposite());
        try {
            GuardedGrid grid = new GuardedGrid(level);
            RoomScan.Room room = RoomScan.scan(grid, pos(inside), RoomScan.DEFAULT_MAX_VOLUME);
            // A volume-limit escape is a real failure, but its partial totals are not room measurements.
            if (!room.enclosed()) return new Snapshot("Open enclosure or survey limit reached",0,0,false);
            Map<String, Integer> hints = new HashMap<>();
            for (RoomScan.Placed p : room.furniture()) hints.merge(p.spec().roomHint(), 1, Integer::sum);
            Map<String, Integer> materials = new HashMap<>();
            Set<Pos> shell = new HashSet<>();
            int crops = 0;
            for (Pos p : room.interior()) {
                BlockPos at = block(p);
                BlockState state = grid.state(at);
                if (state.getBlock() instanceof CropBlock || state.is(Blocks.FARMLAND)) crops++;
                for (Direction d : Direction.values()) {
                    BlockPos next = at.relative(d);
                    Pos n = pos(next);
                    if (room.interior().contains(n) || !shell.add(n)) continue;
                    BlockState wall = grid.state(next);
                    if (!wall.isAir()) materials.merge(BuiltInRegistries.BLOCK.getKey(wall.getBlock()).getPath(), 1, Integer::sum);
                    if (wall.is(Blocks.FARMLAND)) crops++;
                }
            }
            // CleanRoom reads only enclosure from climate; other fields here are deliberately not reported.
            var climate = new RoomClimate.Effects(room.enclosed(), room.volume(), room.floorArea(), 0, 0, 0, crops, 0, 0, 0.0, 0);
            var summary = new RoomSummary(room.volume(), Map.of(), hints, materials, Set.of(), 0,
                    room.windows(), room.doorCount(), crops, climate);
            var spec = CleanRooms.INSTANCE.spec();
            var verdict = CleanRoom.judge(summary, spec);
            String status = verdict.failed().map(t -> t.id()).orElse("clean");
            boolean shut=room.doors().stream().noneMatch(p->open(grid.state(block(p))))
                    && room.windowCells().stream().noneMatch(p->open(grid.state(block(p))));
            return new Snapshot("Enclosure "+(shut?"closed":"venting")+"  •  "+status
                    +"  •  doors "+room.doorCount()+"/"+spec.maxDoors()
                    +"  •  filters "+verdict.filters()+"/"+verdict.filtersNeeded()
                    +"  •  clean surfaces "+Math.round(verdict.share()*100)+"% of "+Math.round(spec.cleanShare()*100)
                    +"% required  •  crop cells "+crops,room.volume(),verdict.filters(),shut && verdict.clean());
        } catch (Unavailable ignored) {
            return null;
        }
    }

    private static boolean open(BlockState state) {
        String door=ServiceSite.property(state,"open");
        String window=ServiceSite.property(state,"windowstate");
        return door.equals("true") || window.startsWith("open");
    }
    private static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }
    private static BlockPos block(Pos p) { return new BlockPos(p.x(), p.y(), p.z()); }
    private static final class Unavailable extends RuntimeException {}

    /** Reject unknown cells rather than letting unloaded space turn into a false wall or an apparent leak. */
    private static final class GuardedGrid implements BlockGrid {
        private final ServerLevel level;
        private final LevelBlockGrid grid;
        GuardedGrid(ServerLevel level) { this.level = level; this.grid = new LevelBlockGrid(level); }
        private void require(int x, int y, int z) {
            BlockPos p = new BlockPos(x, y, z);
            if (level.isOutsideBuildHeight(p.above(2)) || level.isOutsideBuildHeight(p.below(2))
                    || !LoadedBlockGrid.readyAround(level, p, 2)) throw new Unavailable();
        }
        BlockState state(BlockPos p) { require(p.getX(), p.getY(), p.getZ()); return level.getBlockState(p); }
        @Override public Kind kind(int x, int y, int z) { require(x, y, z); return grid.kind(x, y, z); }
        @Override public FurnitureSpec furniture(int x, int y, int z) { require(x, y, z); return grid.furniture(x, y, z); }
        @Override public boolean unworked(int x, int y, int z) { require(x, y, z); return grid.unworked(x, y, z); }
        @Override public Step step(int x, int y, int z) { require(x, y, z); return grid.step(x, y, z); }
        // No level-wide adornment enumeration: only furniture at scanned cells is observed.
    }
}
