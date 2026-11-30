package com.cybersicilian.exile.compat.tradingpost;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomsAt;
import com.cybersicilian.exile_commons.world.MarketHalls;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Fuzs' Trading Post works only in a Market Hall (Ian, 2026-11-29): an enclosed room big enough to be a proper
 * building, typed {@link RoomType#MARKET_HALL} by Exile Commons' room rules because the post stands in it. It trades
 * only with the merchants standing in that same hall (townspeople keeping shop, road peddlers), not with everyone
 * within its range. {@code mixin.tradingpost.TradingPostHallMixin} calls this from the block's use. A post placed or
 * opened in a hall tells the town it has one ({@link MarketHalls}, #1005), so its shopkeepers go there at market time.
 */
public final class MarketHallPost {
    /** The hall of the use in progress, between the gate and the merchant search of one server-side click. */
    private static final ThreadLocal<RoomsAt.Room> HALL = new ThreadLocal<>();
    private static final ResourceLocation POST = ResourceLocation.fromNamespaceAndPath("tradingpost", "trading_post");

    private MarketHallPost() {
    }

    /** True when the post at {@code pos} stands in a Market Hall; otherwise tells the player why it won't open. */
    public static boolean open(Level level, BlockPos pos, Player player) {
        HALL.remove();
        Optional<RoomsAt.Room> room = RoomsAt.roomAt(level, pos);
        if (room.isPresent() && room.get().type() == RoomType.MARKET_HALL) {
            HALL.set(room.get());
            if (level instanceof ServerLevel server) MarketHalls.record(server, pos);
            return true;
        }
        Component why;
        if (room.isEmpty()) why = Component.translatable("message.exile_compat.trading_post.outdoors");
        else if (room.get().type() == RoomType.UNKNOWN) why = Component.translatable("message.exile_compat.trading_post.too_small");
        else why = Component.translatable("message.exile_compat.trading_post.not_a_hall", room.get().type().id().replace('_', ' '));
        player.displayClientMessage(why, true);
        return false;
    }

    /** A Trading Post placed in a Market Hall records the hall for its town. */
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !POST.equals(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()))) return;
        RoomsAt.typeAt(level, event.getPos()).filter(t -> t == RoomType.MARKET_HALL).ifPresent(t -> MarketHalls.record(level, event.getPos()));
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
