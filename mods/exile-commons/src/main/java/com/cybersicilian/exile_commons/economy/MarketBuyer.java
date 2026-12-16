package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownStock;
import com.cybersicilian.exile_core.shop.ShopValues;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Market goods at any merchant's counter (Ian, 2026-11-29: "the market goods should be especially privileged for
 * trading"). A commodity always sells, each unit at the better of two prices: the town's market, when the player
 * stands in a town that wants it (sold as the Export Post sells: stock rises, the treasury pays, each unit cheaper
 * than the last), or the merchant's own traveller's cut of the base value, which takes whatever the town won't or
 * can't afford. Everything quoted here is flagged as a market good, so the shop shows it apart. Other goods sell
 * only to a merchant's own "will buy" offers.
 */
public final class MarketBuyer implements ShopValues.Buyer {
    /** What a travelling merchant pays for a commodity, as a share of its base value. */
    public static final double TRAVELLER_CUT = 0.6;

    /** Units the town takes from a sale of {@code units} and the copper it pays for them. */
    record TownTake(int units, long copper) {}

    @Override
    public Optional<ShopValues.Quote> quote(ServerPlayer player, ItemStack stack) {
        return EconomyData.commodityFor(stack).map(c -> {
            TownTake t = townTake(player, c, stack);
            return new ShopValues.Quote(t.copper + (stack.getCount() - t.units) * travellerPrice(player, c), true);
        });
    }

    @Override
    public long sell(ServerPlayer player, ItemStack stack) {
        Optional<Commodity> commodity = EconomyData.commodityFor(stack);
        if (commodity.isEmpty()) return 0;
        Commodity c = commodity.get();
        long paid = 0;
        int units = townTake(player, c, stack).units;
        Optional<SettlementData.Town> town = town(player, c);
        if (units > 0 && town.isPresent()) {
            ItemStack offered = stack.copyWithCount(units);
            int stored = units - TownStock.put(player.serverLevel(), town.get(), offered, false).getCount();
            Market.Trade t = town.get().settlement.market.sellToTown(c, stored, town.get().settlement.target(c), 1.0);
            stack.shrink(t.units());
            paid += t.coins();
            SettlementData.get(player.getServer()).setDirty();
        }
        paid += stack.getCount() * travellerPrice(player, c);
        stack.setCount(0);
        return paid;
    }

    /** How many units the town buys before its price falls below the traveller's or its treasury runs out. */
    static TownTake townTake(ServerPlayer player, Commodity c, ItemStack stack) {
        Optional<SettlementData.Town> town = town(player, c);
        if (town.isEmpty()) return new TownTake(0, 0);
        TownStock.refresh(player.serverLevel(), town.get());
        int units = stack.getCount() - TownStock.put(player.serverLevel(), town.get(), stack, true).getCount();
        Market market = town.get().settlement.market;
        double target = town.get().settlement.target(c);
        double stock = market.stock(c.id());
        long treasury = market.treasury(), paid = 0, floor = travellerPrice(player, c);
        int n = 0;
        for (; n < units; n++, stock++) {
            long unit = PriceLevel.apply(PriceRule.unitPrice(c.baseValue(), stock, target), market.level());
            if (unit < floor || unit > treasury) break;
            treasury -= unit;
            paid += unit;
        }
        return new TownTake(n, paid);
    }

    /** The traveller's cut, at the server's price level times the ring the player stands in, like every town price. */
    static long travellerPrice(ServerPlayer player, Commodity c) {
        return Math.max(1, Math.round(c.baseValue() * TRAVELLER_CUT * RingPrices.levelAt(player.serverLevel(), player.blockPosition())));
    }

    /** The town the player is standing in, when it is big enough to want this commodity. */
    static Optional<SettlementData.Town> town(ServerPlayer player, Commodity c) {
        return SettlementData.get(player.getServer()).townAt(player.serverLevel(), player.blockPosition())
                .filter(t -> c.minTier().ordinal() <= t.settlement.tier.ordinal());
    }
}
