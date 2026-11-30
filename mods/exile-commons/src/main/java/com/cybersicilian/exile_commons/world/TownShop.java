package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Townspeople keep shop for their trade (Ian, 2026-11-29): a worker sells their trade's product out of the town's
 * stock and buys the inputs it uses with the town's treasury, at the town market's prices in pack coins
 * ({@link ShopLots}). Goods their town is too small to trade in are not offered. The offers are vanilla
 * {@link MerchantOffer}s, so a townsperson's own trade window (Exile Core's shop), Fuzs' Trading Post and anything
 * else that trades with a {@link net.minecraft.world.item.trading.Merchant} all see the same shop.
 *
 * <p>A commodity is a tag of goods; a shopkeeper deals in the tag's first item. Selling any other item of the tag
 * goes through the shop counter, which takes every market good ({@code MarketBuyer}).
 */
public final class TownShop {
    /** One visit's offers and the lot behind each, built at game time {@code builtAt}. */
    public record Stall(MerchantOffers offers, Map<MerchantOffer, ShopLots.Lot> lots, long builtAt) {
        static Stall empty(long at) {
            return new Stall(new MerchantOffers(), new IdentityHashMap<>(), at);
        }
    }

    private TownShop() {
    }

    /** What a townsperson has for sale and wants to buy right now; empty for the jobless, guards and strangers. */
    public static Stall open(ServerLevel level, UUID person) {
        Stall stall = Stall.empty(level.getGameTime());
        Optional<SettlementData.Town> town = townOf(level, person);
        if (town.isEmpty()) return stall;
        Settlement s = town.get().settlement;
        Townsperson p = s.person(person).orElse(null);
        Profession job = p == null || p.profession == null ? null : DailyTick.professions.get(p.profession);
        if (job == null) return stall;
        // Vanilla merchant offers settle after goods have moved and cannot reserve stockpile capacity.
        // Leave them unavailable until the transfer can be checked atomically. The market counter remains usable.
        return stall;
    }

    /**
     * A trade went through: the town's stock and treasury move by the lot, the customer is remembered for it, and
     * what the treasury can no longer pay for is sold out for the rest of the visit.
     */
    public static void settle(ServerLevel level, UUID person, Stall stall, MerchantOffer offer, @Nullable Player customer) {
        ShopLots.Lot lot = stall.lots().get(offer);
        Optional<SettlementData.Town> town = townOf(level, person);
        if (lot == null || town.isEmpty()) return;
        Settlement s = town.get().settlement;
        ShopLots.apply(s.market, lot);
        if (customer != null) s.person(person).ifPresent(p -> p.feel(customer.getUUID(), Relationship.Event.TRADE));
        stall.lots().forEach((o, l) -> {
            if (l.side() == ShopLots.Side.BUYS && l.copper() > s.market.treasury()) o.setToOutOfStock();
        });
        SettlementData.get(level.getServer()).setDirty();
    }

    private static void offer(Stall stall, Settlement s, String commodity, ShopLots.Side side) {
        Commodity c = DailyTick.goods.get(commodity).orElse(null);
        Item item = c == null ? null : goods(commodity).orElse(null);
        if (item == null || c.minTier().ordinal() > s.tier.ordinal()) return;
        int stack = item.getDefaultMaxStackSize();
        Optional<ShopLots.Lot> lot = side == ShopLots.Side.SELLS
                ? ShopLots.sells(s.market, c, s.target(c), stack)
                : ShopLots.buys(s.market, c, s.target(c), stack);
        lot.ifPresent(l -> {
            MerchantOffer o = offerFor(l, item);
            stall.offers().add(o);
            stall.lots().put(o, l);
        });
    }

    /** A lot as a vanilla offer: goods for coins in up to two stacks, or goods for one stack of coins. */
    static MerchantOffer offerFor(ShopLots.Lot lot, Item item) {
        ItemStack goods = new ItemStack(item, lot.units());
        if (lot.side() == ShopLots.Side.SELLS) {
            List<ShopLots.Coin> coins = ShopLots.cost(lot.copper());
            Optional<ItemCost> second = coins.size() > 1 ? Optional.of(cost(coins.get(1))) : Optional.empty();
            return new MerchantOffer(cost(coins.get(0)), second, goods, 0, lot.uses(), 0, 0F);
        }
        ShopLots.Coin pay = ShopLots.payout(lot.copper());
        return new MerchantOffer(new ItemCost(item, lot.units()), Optional.empty(),
                new ItemStack(CommonsRegistries.coin(pay.kind()), pay.count()), 0, lot.uses(), 0, 0F);
    }

    private static ItemCost cost(ShopLots.Coin coin) {
        return new ItemCost(CommonsRegistries.coin(coin.kind()), coin.count());
    }

    /** The item a shopkeeper deals in for a commodity: the first in its tag. */
    public static Optional<Item> goods(String commodity) {
        return EconomyData.tag(commodity).flatMap(BuiltInRegistries.ITEM::getTag)
                .flatMap(set -> set.stream().findFirst()).map(Holder::value);
    }

    static Optional<SettlementData.Town> townOf(ServerLevel level, UUID person) {
        for (SettlementData.Town town : SettlementData.get(level.getServer()).towns()) {
            if (town.settlement.person(person).isPresent()) return Optional.of(town);
        }
        return Optional.empty();
    }
}
