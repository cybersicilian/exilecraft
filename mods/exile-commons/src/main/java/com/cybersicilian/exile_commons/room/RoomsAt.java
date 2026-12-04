package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * The room a block stands in, typed by the rules: Core's room scan from that cell, then {@link RoomTypeRules}. For
 * other mods that ask about one place (Exile Command's post), not for the daily town pass.
 */
public final class RoomsAt {
    private RoomsAt() {
    }

    /** The type of the enclosed room containing {@code pos}, or empty when the cell is not inside a closed room. */
    public static Optional<RoomType> typeAt(Level level, BlockPos pos) {
        RoomScan.Room room = RoomScan.scan(new LevelBlockGrid(level), new Pos(pos.getX(), pos.getY(), pos.getZ()),
                RoomScan.DEFAULT_MAX_VOLUME);
        if (!room.enclosed()) {
            return Optional.empty();
        }
        return Optional.of(RoomTypeRules.classify(RoomSummaries.of(level, room)).best());
    }
}
