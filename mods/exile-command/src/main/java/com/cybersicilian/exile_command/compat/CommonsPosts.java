package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.logic.Territory;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomsAt;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * The one place Exile Command touches Exile Commons, and only once {@code ModList} says Commons is loaded: a post
 * must stand inside a town, in a room Commons types as a command post, and acts only on that town's land.
 */
public final class CommonsPosts {
    private CommonsPosts() {
    }

    /**
     * The town's land round the post: Commons' town radius round its hall. Empty outside a town, where a post
     * can't be opened ({@link #problem}) and an open view closes ({@code Sessions}).
     */
    public static Optional<Territory> territory(ServerLevel level, BlockPos post) {
        return SettlementData.get(level.getServer()).townAt(level, post)
                .map(t -> new Territory(t.center.getX(), t.center.getZ(), SettlementData.TOWN_RADIUS));
    }

    /** The id of the town the post stands in, which keys its squads (#1049). */
    public static Optional<java.util.UUID> town(ServerLevel level, BlockPos post) {
        return SettlementData.get(level.getServer()).townAt(level, post).map(t -> t.settlement.id);
    }

    /** The hall of the town with this id: where its guards watch from and its calm is judged round (#1922). */
    public static Optional<net.minecraft.core.BlockPos> center(ServerLevel level, java.util.UUID town) {
        return SettlementData.get(level.getServer()).town(town).map(t -> t.center);
    }

    /** Commons' town radius: the land a town's alarm looks over. */
    public static int radius() {
        return SettlementData.TOWN_RADIUS;
    }

    /** How many guards the town's books want for its people and guardhouses (Commons' duties), 0 for no such town. */
    public static int guardsWanted(ServerLevel level, java.util.UUID town) {
        return SettlementData.get(level.getServer()).town(town).map(t -> com.cybersicilian.exile_commons.town.Duties.guardsWanted(
                t.settlement.population(), t.settlement.rooms.getOrDefault(RoomType.GUARDHOUSE, 0))).orElse(0);
    }

    /** Whether {@code pos} is inside one of the town's rooms. */
    public static boolean inRoom(ServerLevel level, net.minecraft.core.BlockPos pos) {
        return RoomsAt.roomAt(level, pos).isPresent();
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
