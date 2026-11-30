package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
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
}
