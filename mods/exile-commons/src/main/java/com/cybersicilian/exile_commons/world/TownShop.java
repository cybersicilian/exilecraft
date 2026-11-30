package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.commission.Commission;
import com.cybersicilian.exile_commons.commission.CommissionData;
import com.cybersicilian.exile_commons.commission.Commissions;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.resident.verbs.Wares;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile.rules.body.Hygiene;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.body.Grime;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
 * else that trades with a {@link net.minecraft.world.item.trading.Merchant} all see the same shop. A specialist also
 * keeps their own shop: the town goods they deal in and their wares ({@link ResidentDefinition.Ware}).
 *
 * <p>A commodity is a tag of goods; a shopkeeper deals in the tag's first item. Selling any other item of the tag
 * goes through the shop counter, which takes every market good ({@code MarketBuyer}).
 */
public final class TownShop {
    /** One visit's offers and the lot or ware behind each, built at game time {@code builtAt}. */
    public record Stall(MerchantOffers offers, Map<MerchantOffer, ShopLots.Lot> lots, Map<MerchantOffer, WareLot> wares,
                        long builtAt) {
        static Stall empty(long at) {
            return new Stall(new MerchantOffers(), new IdentityHashMap<>(), new IdentityHashMap<>(), at);
        }
    }

    /** A specialist's ware on offer this visit: its key in the town's daily tally and what one sale pays. */
    public record WareLot(String key, long copper) {
    }

    private TownShop() {
    }

    /**
     * What a townsperson has for sale and wants to buy right now, priced for {@code customer} (null: nobody in
     * particular); empty for the jobless, guards and strangers.
     */
    /** The stall at list price, for no customer in particular (a market stall's display). */
    public static Stall open(ServerLevel level, UUID person) { return open(level, person, null); }

    public static Stall open(ServerLevel level, UUID person, @Nullable Player customer) {
        Stall stall = Stall.empty(level.getGameTime());
        double markup = markup(customer);
        Optional<SettlementData.Town> town = townOf(level, person);
        if (town.isEmpty()) return stall;
        Settlement s = town.get().settlement;
        Townsperson p = s.person(person).orElse(null);
        if (p == null) return stall;
        if (p.isSpecialist()) specialistShop(level, town.get(), p, stall, markup);
        Profession job = p.profession == null ? null : DailyTick.professions.get(p.profession);
        if (job == null) return stall;
        // Vanilla merchant offers settle after goods have moved and cannot reserve stockpile capacity.
        // Leave them unavailable until the transfer can be checked atomically. The market counter remains usable.
        return stall;
    }

    /**
     * The stall {@code open} prices for {@code customer}, put into the offers list already handed out (a trade screen
     * or a Trading Post may hold it), so a customer who walks up grimy is charged as one.
     */
    public static Stall reopen(ServerLevel level, UUID person, @Nullable Stall held, Player customer) {
        Stall fresh = open(level, person, customer);
        if (held == null) return fresh;
        held.offers().clear();
        held.offers().addAll(fresh.offers());
        return new Stall(held.offers(), fresh.lots(), fresh.wares(), fresh.builtAt());
    }

    /** What townsfolk charge this customer over the market's price: more while grimy (Hygiene, #909). */
    static double markup(@Nullable Player customer) {
        return customer == null ? 1.0 : Hygiene.priceFactor(Grime.grimy(customer));
    }

    /** Townsfolk turn away a customer who is grimy and sick (Hygiene, #909). */
    public static boolean shunned(Player customer) {
        boolean sick = !ExileBody.data(customer).sicknesses().active().isEmpty();
        return Hygiene.refusesService(Grime.grimy(customer), sick);
    }

    /**
     * A specialist's own shop, Terraria style: the town goods they deal in (from its stock), then their wares, each
     * opened by its progression flag, restocked at dawn and priced by the seller's mood, then the rewards of the
     * commissions the town has done for them.
     */
    private static void specialistShop(ServerLevel level, SettlementData.Town town, Townsperson p, Stall stall,
                                       double markup) {
        ResourceLocation id = ResourceLocation.tryParse(p.specialist);
        ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
        if (def == null) return;
        Settlement s = town.settlement;
        def.goods().forEach(commodity -> offer(stall, s, commodity, ShopLots.Side.SELLS, markup));
        town.rollWares(s.day);
        double price = Mood.priceFactor(p.needs.mood()) * markup;
        List<ResidentDefinition.Ware> wares = def.wares();
        for (int i = 0; i < wares.size(); i++) {
            ResidentDefinition.Ware ware = wares.get(i);
            if (ware.after().isPresent() && !SpecialistArrivals.flag(level, ware.after().get())) continue;
            if (Wares.grownHere(ware, s.biomes)) continue;
            sellWare(stall, town, Wares.stack(level, ware), p.specialist + "#" + i, ware.perDay(), ware.copper(), price);
        }
        // Rewards of the commissions this town has done for them, one a day (#486).
        CommissionData done = CommissionData.get(level.getServer());
        for (Map.Entry<ResourceLocation, Commission> e : Commissions.by(id)) {
            Commission c = e.getValue();
            if (c.copper() <= 0 || !done.isDone(s.id, e.getKey())) continue;
            ItemStack reward = com.cybersicilian.exile_core.gear.Wares.make(BuiltInRegistries.ITEM.get(c.reward()), c.count());
            sellWare(stall, town, reward, "commission:" + e.getKey(), 1, c.copper(), price);
        }
    }

    /** One of a specialist's own goods on offer, {@code perDay} a day under {@code key}, at its base price times {@code price}. */
    private static void sellWare(Stall stall, SettlementData.Town town, ItemStack goods, String key, int perDay, long base,
                                 double price) {
        int left = perDay - town.waresSold.getOrDefault(key, 0);
        if (goods.isEmpty() || left <= 0) return;
        long copper = ShopLots.warePrice(base, Market.priceLevel(), price);
        List<ShopLots.Coin> coins = ShopLots.cost(copper);
        Optional<ItemCost> second = coins.size() > 1 ? Optional.of(cost(coins.get(1))) : Optional.empty();
        MerchantOffer o = new MerchantOffer(cost(coins.get(0)), second, goods, 0, left, 0, 0F);
        stall.offers().add(o);
        stall.wares().put(o, new WareLot(key, copper));
    }

    /**
     * A trade went through: the town's stock and treasury move by the lot, the customer is remembered for it, and
     * what the treasury can no longer pay for is sold out for the rest of the visit.
     */
    public static void settle(ServerLevel level, UUID person, Stall stall, MerchantOffer offer, @Nullable Player customer) {
        ShopLots.Lot lot = stall.lots().get(offer);
        WareLot ware = stall.wares().get(offer);
        Optional<SettlementData.Town> town = townOf(level, person);
        if ((lot == null && ware == null) || town.isEmpty()) return;
        Settlement s = town.get().settlement;
        if (ware != null) {
            s.market.addTreasury(ware.copper()); // the coins go to the town, so none are made
            town.get().rollWares(s.day);
            town.get().waresSold.merge(ware.key(), 1, Integer::sum);
        } else {
            ShopLots.apply(s.market, lot);
        }
        if (customer != null) s.person(person).ifPresent(p -> p.feel(customer.getUUID(), Relationship.Event.TRADE));
        stall.lots().forEach((o, l) -> {
            if (l.side() == ShopLots.Side.BUYS && l.copper() > s.market.treasury()) o.setToOutOfStock();
        });
        SettlementData.get(level.getServer()).setDirty();
    }

    private static void offer(Stall stall, Settlement s, String commodity, ShopLots.Side side, double markup) {
        Commodity c = DailyTick.goods.get(commodity).orElse(null);
        Item item = c == null ? null : goods(commodity).orElse(null);
        if (item == null || c.minTier().ordinal() > s.tier.ordinal()) return;
        int stack = item.getDefaultMaxStackSize();
        Optional<ShopLots.Lot> lot = side == ShopLots.Side.SELLS
                ? ShopLots.sells(s.market, c, s.target(c), stack, markup)
                : ShopLots.buys(s.market, c, s.target(c), stack);
        lot.ifPresent(l -> {
            MerchantOffer o = offerFor(l, item);
            stall.offers().add(o);
            stall.lots().put(o, l);
        });
    }

    /**
     * A lot as a vanilla offer: goods for coins in up to two stacks, or goods for one stack of coins. Goods sold are
     * made whole ({@code gear.Wares}): a Tinkers tool with real materials, a flask with its brew.
     */
    static MerchantOffer offerFor(ShopLots.Lot lot, Item item) {
        ItemStack goods = com.cybersicilian.exile_core.gear.Wares.make(item, lot.units());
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
