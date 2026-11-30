package com.cybersicilian.exile.compat.tradingpost;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomsAt;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Fuzs' Trading Post works only in a Market Hall (Ian, 2026-11-29): an enclosed room big enough to be a proper
 * building, typed {@link RoomType#MARKET_HALL} by Exile Commons' room rules because the post stands in it. It trades
 * only with the merchants standing in that same hall (townspeople keeping shop, road peddlers), not with everyone
 * within its range. {@code mixin.tradingpost.TradingPostHallMixin} calls this from the block's use.
 */
public final class MarketHallPost {
    /** The hall of the use in progress, between the gate and the merchant search of one server-side click. */
    private static final ThreadLocal<RoomsAt.Room> HALL = new ThreadLocal<>();

    private MarketHallPost() {
    }

    /** True when the post at {@code pos} stands in a Market Hall; otherwise tells the player why it won't open. */
    public static boolean open(Level level, BlockPos pos, Player player) {
        HALL.remove();
        Optional<RoomsAt.Room> room = RoomsAt.roomAt(level, pos);
        if (room.isPresent() && room.get().type() == RoomType.MARKET_HALL) {
            HALL.set(room.get());
            return true;
        }
        Component why;
        if (room.isEmpty()) why = Component.translatable("message.exile_compat.trading_post.outdoors");
        else if (room.get().type() == RoomType.UNKNOWN) why = Component.translatable("message.exile_compat.trading_post.too_small");
        else why = Component.translatable("message.exile_compat.trading_post.not_a_hall", room.get().type().id().replace('_', ' '));
        player.displayClientMessage(why, true);
        return false;
    }

    /** The merchants the post found, less those not standing in its hall. */
    public static List<Entity> inHall(List<Entity> traders) {
        RoomsAt.Room hall = HALL.get();
        HALL.remove();
        if (hall == null) return traders;
        List<Entity> kept = new ArrayList<>(traders);
        kept.removeIf(e -> !hall.holds(e));
        return kept;
    }
}
