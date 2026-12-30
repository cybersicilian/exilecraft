package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Market.Limit;
import com.cybersicilian.exile_commons.economy.Market.Quote;
import com.cybersicilian.exile_commons.economy.MarketBuyer;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Fill;
import com.cybersicilian.exile_commons.economy.trade.LocalMarket;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Book;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Lot;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Ask about a kind of item. Only the server selects the character, market, radius and list prices. */
public final class MarketNews {
    private MarketNews() {}

    public static final int MAX_CARGO = 256;

    public record Read(int ticket, ResourceLocation item, boolean cured, int quantity) implements CustomPacketPayload {
        public static final Type<Read> TYPE = new Type<>(ExileCommons.id("read_markets_v2"));
        static final StreamCodec<FriendlyByteBuf, Read> CODEC = StreamCodec.of((b, r) -> {
            b.writeInt(r.ticket);
            b.writeResourceLocation(r.item);
            b.writeBoolean(r.cured);
            b.writeVarInt(r.quantity);
        }, b -> new Read(b.readInt(), b.readResourceLocation(), b.readBoolean(), Math.clamp(b.readVarInt(), 0, MAX_CARGO)));
        @Override public Type<Read> type() { return TYPE; }
    }

    public enum Venue { SHOP_BUY, SHOP_SELL, COUNTER, TRAY_BUY, STALL_SELL }
    public record Line(Venue venue, Fill fill) {}
    public record Row(String name, int distance, Book book, List<Line> cargo) {}

    public record View(int ticket, int radius, List<Row> rows) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ExileCommons.id("market_news_v2"));
        static final StreamCodec<FriendlyByteBuf, View> CODEC = StreamCodec.of((b, v) -> {
            b.writeInt(v.ticket);
            b.writeVarInt(v.radius);
            b.writeCollection(v.rows, (buf, r) -> {
                buf.writeUtf(r.name);
                buf.writeVarInt(r.distance);
                write(buf, r.book.buy());
                write(buf, r.book.sell());
                buf.writeCollection(r.cargo, (out, line) -> {
                    out.writeEnum(line.venue);
                    out.writeVarInt(line.fill.perLot());
                    Quote q = line.fill.quote();
                    out.writeVarInt(q.units());
                    out.writeVarLong(q.coins());
                    out.writeVarLong(q.first());
                    out.writeVarLong(q.last());
                    out.writeEnum(q.limit());
                });
            });
        }, b -> new View(b.readInt(), b.readVarInt(), b.readList(buf ->
                new Row(buf.readUtf(), buf.readVarInt(), new Book(read(buf), read(buf)), buf.readList(View::line)))));

        private static Line line(FriendlyByteBuf b) {
            Venue venue = b.readEnum(Venue.class);
            int perLot = b.readVarInt();
            Quote quote = new Quote(b.readVarInt(), b.readVarLong(), b.readVarLong(), b.readVarLong(), b.readEnum(Limit.class));
            return new Line(venue, new Fill(perLot, quote));
        }

        @Override public Type<View> type() { return TYPE; }

        private static void write(FriendlyByteBuf b, Lot lot) {
            b.writeVarInt(lot == null ? 0 : lot.units());
            if (lot == null) return;
            b.writeVarLong(lot.price());
            b.writeVarInt(lot.lots());
        }

        private static Lot read(FriendlyByteBuf b) {
            int units = b.readVarInt();
            return units == 0 ? null : new Lot(units, b.readVarLong(), b.readVarInt());
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional()
                .playToServer(Read.TYPE, Read.CODEC, (r, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && ToClient.canReceive(p, View.TYPE))
                        READERS.computeIfAbsent(p, k -> new Reader()).pending = r;
                }))
                .playToClient(View.TYPE, View.CODEC, (v, ctx) -> ctx.enqueueWork(
                        () -> com.cybersicilian.exile_commons.client.MarketCards.accept(v)));
    }

    /** Server thread only. Coalesce fast pointer movement and price at most one new town per tick per reader. */
    private static final Map<ServerPlayer, Reader> READERS = new WeakHashMap<>();
    private static final class Reader {
        Read pending;
        UUID character;
        int next, expires;
        final ArrayDeque<UUID> missing = new ArrayDeque<>();
        final Map<UUID, Prices> cache = new HashMap<>();
    }

    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Reader reader = READERS.get(p);
        if (reader == null) return;
        if (p.tickCount >= reader.expires && reader.pending == null) {
            READERS.remove(p);
            return;
        }
        if (reader.pending == null || p.tickCount < reader.next) return;
        UUID who = Characters.id(p);
        if (!who.equals(reader.character) || reader.missing.isEmpty() && p.tickCount >= reader.expires) {
            reader.missing.clear();
            reader.cache.clear();
            reader.character = who;
            reader.expires = p.tickCount + 100;
        }
        var data = SettlementData.get(p.server);
        int radius = MarketDepth.radius(ExileSkills.level(p, Skill.TRADE));
        // Walking the world registry once per request is enough. Price the missing books over successive ticks.
        if (reader.missing.isEmpty() && !TownShop.shunned(p)) {
            var known = TownBook.markets(p);
            for (Town t : data.towns()) {
                UUID id = t.settlement.id;
                if (!reader.cache.containsKey(id) && inRange(p, t, radius) && known.test(t)) reader.missing.add(id);
            }
        }
        if (!reader.missing.isEmpty()) {
            UUID id = reader.missing.remove();
            data.town(id).filter(t -> inRange(p, t, radius)).ifPresent(t -> reader.cache.put(id, prices(p, t)));
            if (!reader.missing.isEmpty()) return;
        }
        Read request = reader.pending;
        var item = BuiltInRegistries.ITEM.getOptional(request.item);
        var rows = new ArrayList<Row>();
        if (item.isPresent() && !TownShop.shunned(p)) {
            ItemStack sample = new ItemStack(item.get());
            if (request.cured) sample.set(ExileFood.CURED.get(), net.minecraft.util.Unit.INSTANCE);
            var commodity = EconomyData.commodityFor(sample).orElse(null);
            long purse = request.quantity > 0 ? Purse.spendable(p) : 0;
            boolean exact = request.quantity > 0 && com.cybersicilian.exile_core.skills.Precision.exactChange(p);
            var known = TownBook.markets(p);
            for (var entry : reader.cache.entrySet()) {
                Town town = data.town(entry.getKey()).orElse(null);
                if (town == null || !inRange(p, town, radius) || !known.test(town)) continue;
                var s = town.settlement;
                Prices prices = entry.getValue();
                Book book = request.cured ? Book.EMPTY : prices.items.getOrDefault(item.get(), Book.EMPTY);
                boolean accepted = commodity != null && commodity.minTier().ordinal() <= s.tier.ordinal();
                long floor = accepted ? MarketBuyer.travellerPrice(commodity, s.market.level()) : 0;
                if (prices.counter && accepted) {
                    book = MarketDepth.counter(book, s.market, commodity, s.target(commodity), floor, sample.getMaxStackSize());
                }
                if (book.buy() == null && book.sell() == null) continue;
                int distance = (int) Math.round(Math.hypot(p.getBlockX() - town.center.getX(), p.getBlockZ() - town.center.getZ()));
                var cargo = request.quantity == 0 ? List.<Line>of() : prices.cargo(town, sample, request.cured,
                        commodity, floor, request.quantity, purse, exact);
                rows.add(new Row(s.name, distance, book, cargo));
            }
        }
        rows.sort(Comparator.comparingInt(Row::distance).thenComparing(Row::name));
        reader.pending = null;
        reader.next = p.tickCount + 3;
        ToClient.send(p, new View(request.ticket, radius, rows));
    }

    static boolean inRange(ServerPlayer p, Town t, int radius) {
        return t.dimension.equals(p.level().dimension().location().toString())
                && TownGround.inColumn(t.center.getX(), t.center.getZ(), p.getBlockX(), p.getBlockZ(), radius);
    }

    record Offer(boolean buying, Lot lot) {}

    /** Keep each alternative separate. A stall, a shop window and a loose sale draw on the same town. */
    record Prices(Map<Item, Book> items, boolean counter, Map<Item, List<Offer>> visits,
                  Map<String, Double> trays, double stall) {
        List<Line> cargo(Town town, ItemStack sample, boolean cured, Commodity good, long floor,
                         int quantity, long purse, boolean exact) {
            var s = town.settlement;
            var market = s.market;
            List<Line> lines = new ArrayList<>();
            Fill buy = null, sell = null;
            if (!cured) for (Offer offer : visits.getOrDefault(sample.getItem(), List.of())) {
                if (offer.buying) buy = Fill.best(buy, offer.lot, true, quantity, purse);
                else sell = Fill.best(sell, offer.lot, false, quantity, market.treasury());
            }
            if (buy != null) lines.add(new Line(Venue.SHOP_BUY, buy));
            if (sell != null) lines.add(new Line(Venue.SHOP_SELL, sell));
            if (good == null) return lines;
            double target = s.target(good);
            if (floor > 0 && counter) {
                var bid = market.quoteSale(good, Math.min(quantity, sample.getMaxStackSize()), target, 1, false, floor);
                if (bid.units() > 0 || sell == null) lines.add(stacked(Venue.COUNTER, bid, quantity));
            }
            int count = Math.min(quantity, sample.getMaxStackSize());
            Double factor = trays.get(good.id());
            if (!cured && factor != null && TownShop.goods(good.id()).filter(sample::is).isPresent()) {
                Quote q = market.quotePurchase(good, count, target, factor, exact, purse, TownWants.reserve(s, good));
                lines.add(stacked(Venue.TRAY_BUY, q, quantity));
            }
            if (floor > 0 && Double.isFinite(stall)) {
                lines.add(stacked(Venue.STALL_SELL, market.quoteSale(good, count, target, stall, exact, 0), quantity));
            }
            return lines;
        }

        private static Line stacked(Venue venue, Quote q, int quantity) {
            if (q.limit() == Limit.FILLED && q.units() < quantity)
                q = new Quote(q.units(), q.coins(), q.first(), q.last(), Limit.STACK);
            return new Line(venue, new Fill(1, q));
        }
    }

    /** Today's list prices, available for route planning outside business hours too.
     * Read the ledger only. Opening the actual shop rechecks physical stock and current availability. */
    static Prices prices(ServerPlayer p, Town town) {
        var level = p.serverLevel();
        var s = town.settlement;
        var roster = TownShops.keepers(level, town);
        var keeper = LocalMarket.keeper(s);
        Map<Item, Book> items = new HashMap<>();
        UUID who = Characters.id(p);
        boolean counter = false;
        Map<Item, List<Offer>> visits = new HashMap<>();
        Map<String, Double> trays = new HashMap<>();
        double best = Double.POSITIVE_INFINITY;
        for (var person : s.people) {
            if (person.isChild(s.day) || Absences.away(s, person) || TownShop.closed(level, town, person)
                    || !Regard.trades(person.relationship(who))) continue;
            var stall = TownShop.listPrices(level, town, person, p, roster, keeper);
            counter |= person == keeper || !stall.offers().isEmpty();
            var front = town.shops.get(person.id);
            if (front != null) {
                double factor = MarketStallBlock.factor(person, p);
                best = Math.min(best, factor);
                MarketStallBlock.trays(stall).limit(front.rank().goods())
                        .forEach(g -> trays.merge(g.commodity(), factor, Math::min));
            }
            for (var offer : stall.offers()) {
                boolean buying = Purse.value(offer.getBaseCostA()) > 0;
                ItemStack goods = buying ? offer.getResult() : offer.getBaseCostA();
                long price = buying ? beads(offer.getBaseCostA()) + beads(offer.getCostB()) : beads(offer.getResult());
                if (goods.isEmpty() || price <= 0 || offer.isOutOfStock()) continue;
                int lots = offer.getMaxUses() - offer.getUses();
                if (!buying) lots = (int) Math.min(lots, s.market.treasury() / price);
                if (lots < 1) continue;
                Item item = goods.getItem();
                Lot lot = new Lot(goods.getCount(), price, lots);
                items.put(item, items.getOrDefault(item, Book.EMPTY).with(buying, lot));
                visits.computeIfAbsent(item, k -> new ArrayList<>()).add(new Offer(buying, lot));
            }
        }
        return new Prices(items, counter, visits, trays, best);
    }

    private static long beads(ItemStack stack) { return Purse.value(stack) * stack.getCount(); }
}
