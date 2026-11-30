package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.Optional;
import com.cybersicilian.exile.rules.BlockGrid;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * The room a block stands in, typed by the rules: Core's room scan from that cell, then {@link RoomTypeRules}. For
 * other mods that ask about one place (Exile Command's post, the Trading Post's Market Hall), not for the daily town
 * pass.
 */
public final class RoomsAt {
    private RoomsAt() {
    }

    /** An enclosed room: its type and the open cells inside it. */
    public record Room(RoomType type, Set<Pos> interior) {
        public boolean contains(BlockPos pos) {
            return interior.contains(new Pos(pos.getX(), pos.getY(), pos.getZ()));
        }

        /** True when the entity stands in the room (its feet are in one of the room's cells). */
        public boolean holds(Entity entity) {
            return contains(entity.blockPosition());
        }
    }

    /** The enclosed room containing {@code pos}, or empty when the cell is not inside a closed room. */
    public static Optional<Room> roomAt(Level level, BlockPos pos) {
        RoomScan.Room room = RoomScan.scan(new LevelBlockGrid(level), new Pos(pos.getX(), pos.getY(), pos.getZ()),
                RoomScan.DEFAULT_MAX_VOLUME);
        if (!room.enclosed()) {
            return Optional.empty();
        }
        return Optional.of(new Room(RoomTypeRules.classify(RoomSummaries.of(level, room)).best(), room.interior()));
    }

    /** The type of the enclosed room containing {@code pos}, or empty when the cell is not inside a closed room. */
    public static Optional<RoomType> typeAt(Level level, BlockPos pos) {
        return roomAt(level, pos).map(Room::type);
    }

    /**
     * The type of the room a block hangs in: the room containing {@code pos} when its cell is open (a banner), else the
     * room of its first open neighbour, above then around (a head or a case). One scan at most.
     */
    public static Optional<RoomType> typeNear(Level level, BlockPos pos) {
        LevelBlockGrid grid = new LevelBlockGrid(level);
        if (open(grid, pos)) return typeAt(level, pos);
        for (Direction d : new Direction[] {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            BlockPos n = pos.relative(d);
            if (open(grid, n)) return typeAt(level, n);
        }
        return Optional.empty();
    }

    private static boolean open(LevelBlockGrid grid, BlockPos p) {
        return grid.kind(p.getX(), p.getY(), p.getZ()) == BlockGrid.Kind.OPEN;
    }
}
