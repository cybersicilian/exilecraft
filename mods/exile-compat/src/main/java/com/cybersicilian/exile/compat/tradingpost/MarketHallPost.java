package com.cybersicilian.exile.compat.tradingpost;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomsAt;
import com.cybersicilian.exile_commons.world.MarketHalls;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.shop.MerchantCoins;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.Merchant;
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
    /** The hint trigger a refused post fires; the subject is the room type it stands in, or {@code outdoors}. */
    static final String REFUSED = "exile_compat:trading_post_refused";
    private static final ResourceLocation POST = ResourceLocation.fromNamespaceAndPath("tradingpost", "trading_post");

    private MarketHallPost() {
    }

    /**
     * True when the post at {@code pos} stands in a Market Hall. Otherwise it won't open: the knock and dust at the post
     * ({@code Cue.no}), and the first time, the Ledger's Notes get what a hall needs (hint {@code trading_post_hall}).
     */
    public static boolean open(Level level, BlockPos pos, Player player) {
        HALL.remove();
        Optional<RoomsAt.Room> room = RoomsAt.roomAt(level, pos);
        if (room.isPresent() && room.get().type() == RoomType.MARKET_HALL) {
            HALL.set(room.get());
            if (level instanceof ServerLevel server) MarketHalls.record(server, pos);
            return true;
        }
        if (player instanceof ServerPlayer p) {
            Cue.no(p, pos, Why.PLACE);
            ExileHints.fire(p, REFUSED, room.map(r -> r.type().id()).orElse("outdoors"));
        }
        return false;
    }

    /** A Trading Post placed in a Market Hall records the hall for its town. */
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !POST.equals(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()))) return;
        RoomsAt.typeAt(level, event.getPos()).filter(t -> t == RoomType.MARKET_HALL).ifPresent(t -> MarketHalls.record(level, event.getPos()));
    }

    /**
     * The merchants the post found, less those not standing in its hall. Each one kept has its offers priced in coins
     * first (rule 8): {@link MerchantCoins} converts on a click, and a merchant nobody has clicked would otherwise show
     * the post its emerald offers.
     */
    public static List<Entity> inHall(List<Entity> traders) {
        RoomsAt.Room hall = HALL.get();
        HALL.remove();
        List<Entity> kept = new ArrayList<>(traders);
        if (hall != null) kept.removeIf(e -> !hall.holds(e));
        for (Entity e : kept) if (e instanceof Merchant m) MerchantCoins.convert(m.getOffers(), e.getType());
        return kept;
    }
}
