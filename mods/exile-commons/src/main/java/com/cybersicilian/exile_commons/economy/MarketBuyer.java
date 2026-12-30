package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownStock;
import com.cybersicilian.exile_core.shop.ShopValues;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Market goods at any merchant's counter (Ian, 2026-11-29: "the market goods should be especially privileged for
 * trading"). Ordinary goods sell at the better of two prices: the town's market, when the player
 * stands in a town that wants it (sold as the Export Post sells: stock rises, the treasury pays, each unit cheaper
 * than the last), or the merchant's own traveller's cut of the base value, which takes whatever the town won't or
 * can't afford. Everything quoted here is flagged as a market good, so the shop shows it apart. Other goods sell
 * only to a merchant's own "will buy" offers. Workshop orders stop when the town's order or purse is full.
 * A partial fill leaves the other items in the customer's hands.
 */
public final class MarketBuyer implements ShopValues.Buyer {
    /** What a travelling merchant pays for a commodity, as a share of its base value. */
    public static final double TRAVELLER_CUT = TradePrices.TRAVELLER;

    @Override public boolean reservesRemainder(ItemStack stack) {
        return EconomyData.commodityFor(stack).filter(Commodity::localOrder).isPresent();
    }

    /** Units the town takes from a sale of {@code units} and the copper it pays for them. */
    record TownTake(int units, long copper) {}

    @Override
    public Optional<ShopValues.Quote> quote(ServerPlayer player, ItemStack stack) {
        return EconomyData.commodityFor(stack).map(c -> {
            TownTake t = townTake(player, c, stack);
            long remainder = c.localOrder() ? 0 : (stack.getCount() - t.units) * travellerPrice(player, c);
            return new ShopValues.Quote(t.copper + remainder, true);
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
            // A local order has workshop storage on the books, just like a professional shop lot.
            Market.Trade t = town.get().settlement.market.sellToTown(c, c.localOrder() ? units : stored, town.get().settlement.target(c), 1.0);
            PriceBook.traded(player.getServer(), town.get().settlement, c.id(), t.units());
            stack.shrink(t.units());
            paid += t.coins();
            SettlementData.get(player.getServer()).setDirty();
        }
        if (c.localOrder()) return paid;
        paid += stack.getCount() * travellerPrice(player, c);
        stack.setCount(0);
        return paid;
    }

    /** How many units the town buys before its price falls below the traveller's or its treasury runs out. */
    static TownTake townTake(ServerPlayer player, Commodity c, ItemStack stack) {
        Optional<SettlementData.Town> town = town(player, c);
        if (town.isEmpty()) return new TownTake(0, 0);
        TownStock.refresh(player.serverLevel(), town.get());
        int units = c.localOrder() ? stack.getCount()
                : stack.getCount() - TownStock.put(player.serverLevel(), town.get(), stack, true).getCount();
        Market market = town.get().settlement.market;
        double target = town.get().settlement.target(c);
        var quote = market.quoteSale(c, units, target, 1, false, travellerPrice(player, c));
        return new TownTake(quote.units(), quote.coins());
    }

    /** The traveller's cut, at the server's price level times the ring the player stands in, like every town price. */
    static long travellerPrice(ServerPlayer player, Commodity c) {
        return travellerPrice(c, RingPrices.levelAt(player.serverLevel(), player.blockPosition()));
    }

    public static long travellerPrice(Commodity c, double level) {
        return TradePrices.traveller(c, level);
    }

    /** The town the player is standing in, when it is big enough to want this commodity. */
    static Optional<SettlementData.Town> town(ServerPlayer player, Commodity c) {
        return SettlementData.get(player.getServer()).townAt(player.serverLevel(), player.blockPosition())
                .filter(t -> c.minTier().ordinal() <= t.settlement.tier.ordinal());
    }
}
