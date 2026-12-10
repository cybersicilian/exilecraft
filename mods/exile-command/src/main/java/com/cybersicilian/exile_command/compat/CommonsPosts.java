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
     * The town's land round the post: the town's ground round its hall, grown with its tier (#2977). Empty outside a town, where a post
     * can't be opened ({@link #problem}) and an open view closes ({@code Sessions}).
     */
    public static Optional<Territory> territory(ServerLevel level, BlockPos post) {
        return SettlementData.get(level.getServer()).townAt(level, post)
                .map(t -> new Territory(t.center.getX(), t.center.getZ(), t.radius()));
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

    /**
     * How many guards the town's books want for its people, guardhouses and guard posts (Commons' duties), 0 for no
     * such town.
     */
    public static int guardsWanted(ServerLevel level, java.util.UUID town) {
        return SettlementData.get(level.getServer()).town(town).map(t -> com.cybersicilian.exile_commons.town.Duties.guardsWanted(
                t.settlement.population(), t.settlement.rooms.getOrDefault(RoomType.GUARDHOUSE, 0), t.settlement.posts)).orElse(0);
    }

    /**
     * Tells the town's books about its guard posts (#1923): each post drafts a guard at the next day's watch, and each
     * manned one adds to the town's safety.
     */
    public static void watch(ServerLevel level, java.util.UUID town, int posts, int manned) {
        SettlementData.get(level.getServer()).town(town).ifPresent(t -> { // not saved: Command reports it again as guards look
            t.settlement.posts = posts;
            t.settlement.postsManned = manned;
        });
    }

    /** Whether it is night in the town by its own clock ({@code TownClock}: a cavern town's lamp-day, #2758). */
    public static boolean night(ServerLevel level, java.util.UUID town) {
        return com.cybersicilian.exile_commons.world.TownClock.night(level, SettlementData.get(level.getServer()).town(town).orElse(null));
    }

    /** The town's safety as its people feel it (0 to 100, guards and posts counted), -1 for no such town. */
    public static int safety(ServerLevel level, java.util.UUID town) {
        return SettlementData.get(level.getServer()).town(town).map(t -> (int) Math.round(t.settlement.safetyWithGuards())).orElse(-1);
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
