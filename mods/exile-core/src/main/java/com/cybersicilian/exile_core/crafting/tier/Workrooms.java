package com.cybersicilian.exile_core.crafting.tier;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.station.Workroom;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Whether a station stands in its family's dedicated workroom (Ian, 2026-12-03: "all diegetic processes need their own
 * dedicated workroom"; {@link Workroom}). The room is the enclosed space the house scanner fills from the open cell
 * over the station ({@link RoomScan}); a block belongs to a family through the block tag
 * {@code exile_core:workroom/<family>}, so any mod's station joins by tag. Stations stand at the room's edge as far as
 * the fill is concerned (they aren't open space), so both the room and the cells round it are read.
 */
public final class Workrooms {
    public static final String TAG_PREFIX = "workroom/";
    /** The largest room read; a hall bigger than this is not a workroom. */
    static final int MAX_VOLUME = 2048;

    private Workrooms() {}

    /** Whether the station at {@code pos} stands in {@code family}'s own enclosed room. */
    public static boolean dedicated(Level level, BlockPos pos, String family) {
        LevelBlockGrid grid = new LevelBlockGrid(level);
        BlockPos start = openBeside(grid, pos);
        if (start == null) return false;
        RoomScan.Room room = RoomScan.scan(grid, new Pos(start.getX(), start.getY(), start.getZ()), MAX_VOLUME);
        if (!room.enclosed()) return false;
        Set<String> families = new HashSet<>();
        Set<BlockPos> seen = new HashSet<>();
        for (Pos p : room.interior()) {
            BlockPos at = new BlockPos(p.x(), p.y(), p.z());
            if (seen.add(at)) families(level.getBlockState(at), families);
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                if (seen.add(n)) families(level.getBlockState(n), families);
            }
        }
        return Workroom.dedicated(true, families, family);
    }

    /** The families a block's {@code exile_core:workroom/<family>} tags put it in. */
    static void families(BlockState s, Set<String> into) {
        s.getTags().forEach(t -> {
            if (t.location().getNamespace().equals(ExileCore.MODID) && t.location().getPath().startsWith(TAG_PREFIX)) {
                into.add(t.location().getPath().substring(TAG_PREFIX.length()));
            }
        });
    }

    @Nullable
    private static BlockPos openBeside(LevelBlockGrid grid, BlockPos pos) {
        Direction[] order = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        for (Direction d : order) {
            BlockPos n = pos.relative(d);
            if (grid.kind(n.getX(), n.getY(), n.getZ()) == BlockGrid.Kind.OPEN) return n;
        }
        return null;
    }
}
