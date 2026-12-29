package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.MarketBuyer;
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

    public record Read(int ticket, ResourceLocation item, boolean cured) implements CustomPacketPayload {
        public static final Type<Read> TYPE = new Type<>(ExileCommons.id("read_markets"));
        static final StreamCodec<FriendlyByteBuf, Read> CODEC = StreamCodec.of((b, r) -> {
            b.writeInt(r.ticket);
            b.writeResourceLocation(r.item);
            b.writeBoolean(r.cured);
        }, b -> new Read(b.readInt(), b.readResourceLocation(), b.readBoolean()));
        @Override public Type<Read> type() { return TYPE; }
    }

    public record Row(String name, int distance, Book book) {}

    public record View(int ticket, int radius, List<Row> rows) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ExileCommons.id("market_news"));
        static final StreamCodec<FriendlyByteBuf, View> CODEC = StreamCodec.of((b, v) -> {
            b.writeInt(v.ticket);
            b.writeVarInt(v.radius);
            b.writeCollection(v.rows, (buf, r) -> {
                buf.writeUtf(r.name);
                buf.writeVarInt(r.distance);
                write(buf, r.book.buy());
                write(buf, r.book.sell());
            });
        }, b -> new View(b.readInt(), b.readVarInt(), b.readList(buf ->
                new Row(buf.readUtf(), buf.readVarInt(), new Book(read(buf), read(buf))))));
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
            var known = TownBook.markets(p);
            for (var entry : reader.cache.entrySet()) {
                Town town = data.town(entry.getKey()).orElse(null);
                if (town == null || !inRange(p, town, radius) || !known.test(town)) continue;
                var s = town.settlement;
                Prices prices = entry.getValue();
                Book book = request.cured ? Book.EMPTY : prices.items.getOrDefault(item.get(), Book.EMPTY);
                if (prices.counter && commodity != null && commodity.minTier().ordinal() <= s.tier.ordinal()) {
                    long floor = Math.max(1, Math.round(commodity.baseValue() * MarketBuyer.TRAVELLER_CUT * s.market.level()));
                    book = MarketDepth.counter(book, s.market, commodity, s.target(commodity), floor, sample.getMaxStackSize());
                }
                if (book.buy() == null && book.sell() == null) continue;
                int distance = (int) Math.round(Math.hypot(p.getBlockX() - town.center.getX(), p.getBlockZ() - town.center.getZ()));
                rows.add(new Row(s.name, distance, book));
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

    record Prices(Map<Item, Book> items, boolean counter) {}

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
        for (var person : s.people) {
            if (person.isChild(s.day) || Absences.away(s, person) || TownShop.closed(level, town, person)
                    || !Regard.trades(person.relationship(who))) continue;
            var stall = TownShop.listPrices(level, town, person, p, roster, keeper);
            counter |= person == keeper || !stall.offers().isEmpty();
            for (var offer : stall.offers()) {
                boolean buying = Purse.value(offer.getBaseCostA()) > 0;
                ItemStack goods = buying ? offer.getResult() : offer.getBaseCostA();
                long price = buying ? beads(offer.getBaseCostA()) + beads(offer.getCostB()) : beads(offer.getResult());
                if (goods.isEmpty() || price <= 0 || offer.isOutOfStock()) continue;
                int lots = offer.getMaxUses() - offer.getUses();
                if (!buying) lots = (int) Math.min(lots, s.market.treasury() / price);
                if (lots < 1) continue;
                Item item = goods.getItem();
                items.put(item, items.getOrDefault(item, Book.EMPTY).with(buying, new Lot(goods.getCount(), price, lots)));
            }
        }
        return new Prices(items, counter);
    }

    private static long beads(ItemStack stack) { return Purse.value(stack) * stack.getCount(); }
}
