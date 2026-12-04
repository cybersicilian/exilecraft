package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomsAt;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * The one place Exile Command touches Exile Commons, and only once {@code ModList} says Commons is loaded: a post
 * must stand inside a town, in a room Commons types as a command post.
 */
public final class CommonsPosts {
    private CommonsPosts() {
    }

    public static Optional<Component> problem(ServerLevel level, BlockPos post) {
        if (SettlementData.get(level.getServer()).townAt(level, post).isEmpty()) {
            return Optional.of(Component.translatable("message.exile_command.no_town"));
        }
        Optional<RoomType> room = RoomsAt.typeAt(level, post);
        if (room.isEmpty()) return Optional.of(Component.translatable("message.exile_command.no_room"));
        if (room.get() != RoomType.COMMAND_POST) {
            return Optional.of(Component.translatable("message.exile_command.wrong_room", room.get().id().replace('_', ' ')));
        }
        return Optional.empty();
    }
}
