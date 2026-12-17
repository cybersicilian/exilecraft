package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomsAt;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The town's Market Hall (#677): an enclosed room typed {@link RoomType#MARKET_HALL} (its fixture is a Trading Post).
 * Exile Compat records it when a post is placed or opened in one ({@link #record}); the daily step forgets it once
 * the room stops being a hall ({@link #check}). At the market hour a townsperson who keeps shop stands in it
 * ({@link #anchor}), so the hall is where the town trades. A town with no hall trades at its buildings' stalls
 * ({@link #stalls}).
 */
public final class MarketHalls {
    /** How far from the hall's fixture a shopkeeper strays at market time: close enough to stay inside its walls. */
    public static final int ROAM = 2;
    /** Blocks around the hall that must be loaded to judge it (the room scan's reach). */
    public static final int SCAN_REACH = 16;

    /**
     * Where a shopkeeper keeps a stall of their own trade in a town with no Market Hall, if anywhere: Exile Command sets
     * it to the stall points of the buildings its towns raise from blueprints (#2519). Empty by default.
     */
    public static volatile BiFunction<SettlementData.Town, Townsperson, Optional<BlockPos>> stalls = (town, person) -> Optional.empty();

    private MarketHalls() {}

    /** Records the hall whose fixture is at {@code fixture} for the town it stands in, if any. */
    public static void record(ServerLevel level, BlockPos fixture) {
        SettlementData data = SettlementData.get(level.getServer());
        data.townAt(level, fixture).ifPresent(town -> {
            if (fixture.equals(town.marketHall)) return;
            town.marketHall = fixture.immutable();
            data.setDirty();
        });
    }

    /** Forgets the town's hall when its room is no longer a Market Hall (only judged while its ground is loaded). */
    public static void check(ServerLevel level, SettlementData data, SettlementData.Town town) {
        BlockPos hall = town.marketHall;
        if (hall == null || !level.hasChunksAt(hall.offset(-SCAN_REACH, 0, -SCAN_REACH), hall.offset(SCAN_REACH, 0, SCAN_REACH))) return;
        if (RoomsAt.typeAt(level, hall).filter(t -> t == RoomType.MARKET_HALL).isEmpty()) {
            town.marketHall = null;
            data.setDirty();
        }
    }

    /**
     * Where a townsperson stands now: at the market hour, for one who keeps shop, behind their own stall, shop or
     * emporium ({@link ShopFronts}); with only a table at home, the hall, else a stall of their trade ({@link #stalls}),
     * else the table; otherwise empty.
     */
    static Optional<BlockPos> anchor(DayPlan.Phase phase, SettlementData.Town town, Townsperson person) {
        if (phase != DayPlan.Phase.MARKET || !keepsShop(person)) return Optional.empty();
        Optional<ShopFronts.Front> own = ShopFronts.of(town, person.id);
        if (own.filter(f -> f.rank() != com.cybersicilian.exile_commons.economy.ShopRank.CELLAR).isPresent()) return own.map(ShopFronts.Front::stand);
        return town.marketHall != null ? Optional.of(town.marketHall)
                : stalls.apply(town, person).or(() -> own.map(ShopFronts.Front::stand));
    }

    /** A specialist, or a worker whose trade the town knows (the ones a stall or a post lists). */
    static boolean keepsShop(Townsperson person) {
        return person.isSpecialist() || person.profession != null && DailyTick.professions.containsKey(person.profession);
    }
}
