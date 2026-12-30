package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.CoinItem;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_legends.folk.WordHooks;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Travelling merchants' world glue: {@link MerchantRules} decides, this moves goods and coin between a merchant's
 * purse, their pack and the towns' markets. A merchant is always on exactly one {@link Traveler} leg, a road leg or a
 * stay at a square ({@link Traveler#isStay}), so {@link RoadsManager}'s walker machinery shows them either way; when a
 * leg ends, the next one starts here. They replace vanilla's wandering trader. They obey the realms' law on the roads
 * ({@link TownTrade#law()}, #1914): no leg along a shut road, and the toll on what they sell where they arrive, paid
 * from the purse to the town the goods entered, as Commons' daily trade pays it.
 */
final class MerchantCircuits {
    /** Off for a pack that wants vanilla's wandering trader and its llamas back. */
    static volatile boolean replaceWanderingTraders = true;
    /** Goods a merchant offers to buy from a player at once. */
    private static final int WANTS_SHOWN = 4;
    /** Most of one good a merchant buys from players in one sitting. */
    private static final int MOST_BOUGHT = 16;
    private static final Random RNG = new Random();

    private MerchantCircuits() {
    }

    /**
     * Vanilla's wandering trader and its llamas never join: the circuit merchants replace them. A deep camp's trader
     * ({@link DeepCamps#MARK}, #1181) is the pack's own, though it wears the wandering trader's body, and stays: turned
     * away with the rest, no camp ever had its trader ({@code DeepCamps.camp} returned null, 2026-12-14).
     */
    static void onJoin(EntityJoinLevelEvent event) {
        if (!replaceWanderingTraders || event.getLevel().isClientSide()) return;
        EntityType<?> type = event.getEntity().getType();
        if (type != EntityType.WANDERING_TRADER && type != EntityType.TRADER_LLAMA) return;
        if (event.getEntity().getPersistentData().hasUUID(DeepCamps.MARK)) return;
        event.setCanceled(true);
    }

    static Optional<Merchant> merchant(RoadsData data, @Nullable UUID id) {
        if (id == null) return Optional.empty();
        return data.merchants.stream().filter(m -> m.id.equals(id)).findFirst();
    }

    /** Daily: a network keeps {@link MerchantRules#wanted} merchants; a merchant who lost their leg starts a stay. */
    static void daily(MinecraftServer server, RoadsData data, Map<UUID, RoadPlanner.TownView> views,
                      List<RoadPlanner.LinkView> links) {
        if (views.isEmpty()) return;
        double now = RoadsManager.now(server);
        for (Merchant m : data.merchants) {
            boolean onLeg = data.travelers.stream().anyMatch(t -> t.id.equals(m.leg) && t.status == Traveler.Status.ON_ROAD);
            if (onLeg) continue;
            RoadPlanner.TownView at = views.getOrDefault(m.town, views.values().iterator().next());
            m.reached(at.id(), at.name(), now + MerchantRules.STAY_DAYS);
            data.travelers.add(stay(server, m, at, now, Map.of()));
        }
        List<RoadPlanner.TownView> linked = views.values().stream()
                .filter(v -> links.stream().anyMatch(l -> l.a().equals(v.id()) || l.b().equals(v.id())))
                .sorted((a, b) -> a.name().compareTo(b.name())).toList();
        while (!linked.isEmpty() && data.merchants.size() < MerchantRules.wanted(links.size())) {
            RoadPlanner.TownView at = linked.get(RNG.nextInt(linked.size()));
            UUID id = UUID.randomUUID();
            Merchant m = new Merchant(id, name(id), at.dimension(), at.id(), at.name(), MerchantRules.START_PURSE);
            m.reached(at.id(), at.name(), now + MerchantRules.STAY_DAYS * RNG.nextDouble());
            data.merchants.add(m);
            data.travelers.add(stay(server, m, at, now, Map.of()));
            ServerLevel level = RoadsManager.level(server, at.dimension());
            RoadsManager.record(level != null ? level : server.overworld(), "merchant_began",
                    BlockPos.containing(at.x(), 64, at.z()), Map.of("name", m.name, "town", at.name()), List.of(), false);
        }
    }

    /** A merchant's name (Exile Core's population {@code merchants}, docs/naming.md), matching the look's sex. */
    private static String name(UUID id) {
        return PeopleNames.peoples().person("merchants", Sex.of(Looks.female(id)), new Random(id.getMostSignificantBits()));
    }

    /**
     * Where a merchant stands in a town: its market district's middle when it has painted one (#2464), else the centre
     * the roads see.
     */
    static double[] square(MinecraftServer server, RoadPlanner.TownView at) {
        return SettlementData.get(server).town(at.id()).map(t -> new double[] {t.square().getX(), t.square().getZ()})
                .orElse(new double[] {at.x(), at.z()});
    }

    /** A half day at a town's square, with whatever is left in the pack. */
    private static Traveler stay(MinecraftServer server, Merchant m, RoadPlanner.TownView at, double now, Map<String, Integer> pack) {
        double[] sq = square(server, at);
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, at.id(), at.id(), at.name(), at.name(),
                at.dimension(), sq[0], sq[1], sq[0], sq[1], now, Math.max(0.05, m.stayUntil - now));
        t.merchant = m.id;
        t.people = 1;
        t.cargo.putAll(pack);
        m.leg = t.id;
        return t;
    }

    /**
     * A merchant's leg ended. After a stay they buy a load and set out for the town {@link MerchantRules#next} picks;
     * after a road leg they sell what the town takes and stand at its square. Returns the next leg.
     */
    static Optional<Traveler> legEnded(MinecraftServer server, Traveler t, List<UUID> escorts) {
        RoadsData data = RoadsData.get(server);
        Optional<Merchant> found = merchant(data, t.merchant);
        if (found.isEmpty()) return Optional.empty();
        Merchant m = found.get();
        SettlementData towns = SettlementData.get(server);
        Map<UUID, RoadPlanner.TownView> views = new HashMap<>();
        for (SettlementData.Town town : towns.towns()) views.put(town.settlement.id, RoadsManager.view(town));
        RoadPlanner.TownView here = views.get(t.to);
        if (here == null) return Optional.empty(); // the town is gone; the daily pass starts a stay elsewhere
        Settlement s = towns.town(here.id()).orElseThrow().settlement;
        double now = RoadsManager.now(server);
        towns.setDirty();
        if (!t.isStay()) {
            long beforeSale = m.purse;
            Sold sold = sell(m, s, t.cargo);
            payToll(towns, m, t, sold);
            CaravanWork.delivery(server, t, escorts, t.cargo.keySet().stream()
                    .filter(id -> t.cargo.get(id) > sold.left().getOrDefault(id, 0)).toList());
            CaravanWork.settle(server, t, m, escorts, Math.max(0, m.purse - beforeSale));
            arrived(server, m, t, escorts, s);
            WordHooks.handOver(server, s, m.id, m.words);
            m.reached(here.id(), here.name(), now + MerchantRules.STAY_DAYS);
            return Optional.of(stay(server, m, here, now, sold.left()));
        }
        // What players sold them at the square goes to the town first; then a fresh load for the road.
        Map<String, Integer> pack = sell(m, s, t.cargo).left();
        List<RoadPlanner.LinkView> links = RoadLinks.source.links(towns);
        Optional<MerchantRules.Plan> plan = MerchantRules.next(m, here, views.values(), links, law(towns),
                id -> com.cybersicilian.exile_legends.calendar.HarvestHome.festive(server, id));   // a feast draws them (#1181)
        if (plan.isEmpty()) {
            m.stayUntil = now + MerchantRules.STAY_DAYS;
            return Optional.of(stay(server, m, here, now, pack));
        }
        RoadPlanner.TownView to = plan.get().to();
        Traveler leg = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, here.id(), to.id(), here.name(), to.name(),
                here.dimension(), square(server, here)[0], square(server, here)[1], square(server, to)[0], square(server, to)[1], now,
                RoadPlanner.travelDays(plan.get().link().length(), plan.get().link().kind()));
        leg.merchant = m.id;
        leg.people = 1;
        leg.cargo.putAll(pack);
        buy(m, s, plan.get().cargo()).forEach((k, n) -> leg.cargo.merge(k, n, Integer::sum));
        m.words = WordHooks.gather(server, s);
        m.setOut(to.id(), to.name(), leg.id);
        return Optional.of(leg);
    }

    /** Buys a load at the town's own prices out of the purse; the treasury takes the coin. */
    private static Map<String, Integer> buy(Merchant m, Settlement s, Map<String, Integer> load) {
        Map<String, Integer> got = new HashMap<>();
        load.forEach((id, n) -> DailyTick.goods.get(id).ifPresent(c -> {
            Market.Trade trade = s.market.buyFromTown(c, n, s.target(c), 1.0, m.purse);
            m.purse -= trade.coins();
            if (trade.units() > 0) got.put(id, trade.units());
        }));
        return got;
    }

    /** What a sale to a town left in the pack, and the units and coin it made. */
    private record Sold(Map<String, Integer> left, int units, long coins) {
    }

    /** Sells the pack to the town at its prices; the coin goes to the purse. */
    private static Sold sell(Merchant m, Settlement s, Map<String, Integer> pack) {
        Map<String, Integer> left = new HashMap<>();
        int units = 0;
        long coins = 0;
        for (Map.Entry<String, Integer> e : pack.entrySet()) {
            Optional<Commodity> c = DailyTick.goods.get(e.getKey());
            int sold = 0;
            if (c.isPresent()) {
                Market.Trade trade = s.market.sellToTown(c.get(), e.getValue(), s.target(c.get()), 1.0);
                m.purse += trade.coins();
                coins += trade.coins();
                sold = trade.units();
            }
            units += sold;
            if (e.getValue() - sold > 0) left.put(e.getKey(), e.getValue() - sold);
        }
        return new Sold(left, units, coins);
    }

    /** The realms' law between two linked towns, as merchants obey it. */
    static MerchantRules.Law law(SettlementData towns) {
        return (from, to) -> terms(towns, from, to)
                .map(t -> t.open() ? new MerchantRules.Way(true, t.tollPermille()) : MerchantRules.Way.SHUT)
                .orElse(MerchantRules.Way.FREE);
    }

    /** Commons' terms for goods from one town into another today; empty when either town is gone. */
    private static Optional<TownTrade.Terms> terms(SettlementData towns, UUID from, UUID to) {
        Optional<SettlementData.Town> a = towns.town(from), b = towns.town(to);
        if (a.isEmpty() || b.isEmpty()) return Optional.empty();
        return Optional.of(TownTrade.law().terms(stall(a.get()), stall(b.get())));
    }

    private static TownTrade.Stall stall(SettlementData.Town t) {
        return TownTrade.stall(t.settlement); // with its keep levels (#1926)
    }

    /** The toll on what a road leg sold where it arrived, from the purse to the town the goods entered. */
    private static void payToll(SettlementData towns, Merchant m, Traveler t, Sold sold) {
        terms(towns, t.from, t.to).filter(TownTrade.Terms::open).ifPresent(terms -> {
            long milli = terms.tollPerUnit() * 1000L * sold.units() + sold.coins() * terms.tollPermille();
            long toll = Math.min(m.purse, Math.ceilDiv(milli, 1000));
            if (toll <= 0) return;
            m.purse -= toll;
            terms.keeper().addTreasury(toll);
        });
    }

    private static void arrived(MinecraftServer server, Merchant m, Traveler t, List<UUID> escorts, Settlement s) {
        ServerLevel found = RoadsManager.level(server, t.dimension);
        ServerLevel level = found != null ? found : server.overworld();
        BlockPos at = BlockPos.containing(t.toX, level.getSeaLevel(), t.toZ);
        if (escorts.isEmpty()) {
            RoadsManager.record(level, "merchant_arrived", at, Map.of("name", m.name, "from", t.fromName, "to", t.toName),
                    List.of(), false);
            return;
        }
        SettlementData towns = SettlementData.get(server);
        for (UUID p : escorts) {
            m.thank(p, MerchantRules.ESCORT_REGARD);
            RoadsManager.feel(s, p, Relationship.Event.DEFENDED_TOWN);
            towns.town(t.from).ifPresent(f -> RoadsManager.feel(f.settlement, p, Relationship.Event.LIKED_GIFT));
        }
        RoadsManager.record(level, "merchant_escorted", at, Map.of("name", m.name, "from", t.fromName, "to", t.toName,
                "who", RoadsManager.names(server, escorts)), escorts, false);
    }

    /** A merchant was killed: they are gone for good (the daily pass hires another), and the Chronicle says so. */
    static void died(ServerLevel level, Traveler t, BlockPos at, @Nullable Player killer) {
        RoadsData data = RoadsData.get(level.getServer());
        merchant(data, t.merchant).ifPresent(m -> {
            data.merchants.remove(m);
            if (killer == null) {
                RoadsManager.record(level, "merchant_lost", at, Map.of("name", m.name, "to", t.toName), List.of(), false);
            } else {
                RoadsManager.record(level, "merchant_robbed", at, Map.of("name", m.name, "who",
                        Characters.name(killer), "from", t.fromName, "to", t.toName), List.of(killer.getUUID()), true);
            }
        });
    }

    // --- trading ---

    /**
     * A merchant's offers to one player: what is in the pack at the price paid for it, and what the town ahead (or
     * the one they stand in) is short of, bought for coin while the purse holds out. Goodwill takes off a share.
     */
    static void fillOffers(MinecraftServer server, Merchant m, Traveler t, MerchantOffers offers, @Nullable Player player) {
        SettlementData towns = SettlementData.get(server);
        double off = player == null ? 0 : MerchantRules.discount(m.regard(Characters.id(player)));
        Optional<SettlementData.Town> from = towns.town(t.from);
        for (Map.Entry<String, Integer> c : t.cargo.entrySet()) {
            Optional<Item> item = RoadGoods.INSTANCE.item(c.getKey());
            Optional<Commodity> good = DailyTick.goods.get(c.getKey());
            if (item.isEmpty() || good.isEmpty() || !RoadsManager.canSell(player, good.get(), item.get())) continue;
            long price = from.map(f -> f.settlement.market.price(good.get(), f.settlement.target(good.get())))
                    .orElse(good.get().baseValue());
            offers.add(new MerchantOffer(RoadsManager.coinCost(Math.round(price * (1 - off))), Optional.empty(),
                    new ItemStack(item.get()), c.getValue(), 0, 0F));
        }
        Optional<SettlementData.Town> ahead = towns.town(t.to);
        if (ahead.isEmpty()) return;
        for (String want : MerchantRules.wants(RoadsManager.view(ahead.get()), WANTS_SHOWN)) {
            Optional<Item> item = RoadGoods.INSTANCE.item(want);
            Optional<Commodity> good = DailyTick.goods.get(want);
            if (item.isEmpty() || good.isEmpty()) continue;
            Settlement s = ahead.get().settlement;
            long pay = MerchantRules.buyPrice(s.market.price(good.get(), s.target(good.get())));
            int uses = (int) Math.min(MOST_BOUGHT, m.purse / pay);
            if (uses <= 0) continue;
            offers.add(new MerchantOffer(new ItemCost(item.get()), Optional.empty(), coins(pay), uses, 0, 0F));
        }
    }

    /** A trade went through: the pack and the purse follow it, and the player is a little better liked. */
    static void traded(MinecraftServer server, Merchant m, Traveler t, MerchantOffer offer, @Nullable Player player) {
        ItemStack result = offer.getResult();
        if (result.getItem() instanceof CoinItem coin) {
            RoadGoods.INSTANCE.commodity(offer.getCostA().getItem()).ifPresent(c -> t.cargo.merge(c, 1, Integer::sum));
            m.purse = Math.max(0, m.purse - coin.kind.value * result.getCount());
        } else {
            RoadGoods.INSTANCE.commodity(result.getItem()).ifPresent(c -> t.take(c, 1));
            if (offer.getCostA().getItem() instanceof CoinItem coin) m.purse += coin.kind.value * offer.getCostA().getCount();
        }
        if (player != null) m.thank(Characters.id(player), MerchantRules.TRADE_REGARD);
        RoadsData.get(server).setDirty();
    }

    /** Coins for a price in copper: copper up to 99, else silver (rounded down, at least one). */
    static ItemStack coins(long copper) {
        if (copper < Coins.TOPAZ) return new ItemStack(CommonsRegistries.coin(Coins.Kind.GARNET), (int) Math.max(1, copper));
        return new ItemStack(CommonsRegistries.coin(Coins.Kind.TOPAZ), (int) Math.max(1, Math.min(64, copper / Coins.TOPAZ)));
    }
}
