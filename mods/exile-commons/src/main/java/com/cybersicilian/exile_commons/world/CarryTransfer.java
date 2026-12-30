package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.storage.InventoryLock;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Server-side two-ended errand. Only the side where the carrier stands touches blocks. */
final class CarryTransfer {
    private CarryTransfer() {}
    private static final Set<UUID> BUSY = new HashSet<>();

    enum Result {
        QUOTED("Check this load before storing it."),
        RECEIVED("Delivery accepted. Your pay is here."),
        FULL("Our stores are full. Keep the load and try again."),
        PART("Part of the load is stored. Bring the rest for your pay."),
        SHORT("Bring the full remaining load, in its original ordinary form."),
        ADDRESS("Check the town and recipient on the promise."),
        CLOSED("This offer has changed or expired."),
        PACK("Leave one empty pack slot for the shipment."),
        RESERVED("We need that stock here. Check again after the next delivery."),
        UNFUNDED("The recipient cannot cover the agreed pay yet."),
        ISSUED("The goods are in your pack. Take them to the person named on the promise.");

        private final String fallback;
        Result(String fallback) { this.fallback = fallback; }

        Component words() {
            return Component.translatableWithFallback("exile_commons.errand.shipment." +
                    name().toLowerCase(java.util.Locale.ROOT), fallback);
        }
    }

    /** A board selection binds the whole quote. The recipient and load can change under the same seasonal ask id. */
    static String selection(Errand e) {
        if (e.to() == null) return e.ask().id();
        return e.ask().id() + "|" + UUID.nameUUIDFromBytes(e.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static boolean at(ServerPlayer player, SettlementData.Town town) {
        return !player.isSpectator() && player.isAlive() && !Purse.free(player) && town != null
                && town.contains(player.serverLevel(), player.blockPosition());
    }

    private static boolean ordinary(ItemStack s, TagKey<Item> tag, String good) {
        return !s.isEmpty() && s.is(tag) && ItemStack.isSameItemSameComponents(s, new ItemStack(s.getItem()))
                && EconomyData.commodityFor(s).map(c -> c.id().equals(good)).orElse(false);
    }

    private static String key(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    /** Only plain cargo can leave, so its canonical item id and count are lossless here. */
    record Returning(String good, String item, int count) {
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("good", good);
            tag.putString("item", item);
            tag.putInt("count", count);
            return tag;
        }

        static Returning load(CompoundTag tag) {
            return new Returning(tag.getString("good"), tag.getString("item"), tag.getInt("count"));
        }
    }

    /** Don't issue another shipment until a failed withdrawal has gone back into the home stores. */
    static void returnGoods(ServerLevel level, SettlementData.Town town) {
        Returning r = town.returning;
        if (r == null || !level.getServer().isSameThread() || !town.contains(level, town.center)) return;
        ResourceLocation id = ResourceLocation.tryParse(r.item());
        if (id == null || r.count() < 1) return;
        Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        if (item == null) return;
        ItemStack load = new ItemStack(item, r.count());
        TagKey<Item> tag = EconomyData.tag(r.good()).orElse(null);
        if (tag == null || !ordinary(load, tag, r.good()) || r.count() > load.getMaxStackSize()) return;
        StoreKeeping.observeOpening(level, town);
        ItemStack rest = ExileServices.stockpiles().putFixedNear(level, town.center, SettlementData.TOWN_RADIUS, load, false);
        int restored = r.count() - rest.getCount();
        if (restored <= 0) return;
        town.returning = rest.isEmpty() ? null : new Returning(r.good(), r.item(), rest.getCount());
        moved(SettlementData.get(level.getServer()), town, r.good(), restored);
    }

    private record Snapshot(long tick, java.util.Map<Item, Integer> goods) {}
    private static final java.util.Map<SettlementData.Town, Snapshot> PREVIEW = new java.util.WeakHashMap<>();

    /** One local read per town per board tick. A withdrawal always samples again on the server. */
    static ItemStack available(ServerLevel level, SettlementData.Town town, String good, boolean fresh) {
        TagKey<Item> tag = EconomyData.tag(good).orElse(null);
        if (tag == null || !level.getServer().isSameThread()) return ItemStack.EMPTY;
        Snapshot snapshot = PREVIEW.get(town);
        if (fresh || snapshot == null || snapshot.tick() != level.getGameTime()) {
            snapshot = new Snapshot(level.getGameTime(), ExileServices.stockpiles().fixedAvailable(level, town.center,
                    SettlementData.TOWN_RADIUS));
            PREVIEW.put(town, snapshot);
        }
        ItemStack best = ItemStack.EMPTY;
        for (var entry : snapshot.goods().entrySet()) {
            ItemStack item = new ItemStack(entry.getKey());
            int count = Math.min(item.getMaxStackSize(), entry.getValue());
            if (count <= 0 || count < best.getCount() || !ordinary(item, tag, good)) continue;
            if (count > best.getCount() || key(item).compareTo(key(best)) < 0) best = item.copyWithCount(count);
        }
        return best;
    }

    /** Apply a real stock delta once to the books AND to the physical reconciler. */
    private static void moved(SettlementData data, SettlementData.Town town, String good, int count) {
        if (count == 0) return;
        PREVIEW.remove(town);
        town.settlement.market.addStock(good, count);
        town.shelves.moved(good, count);
        data.setDirty();
    }

    private static int emptySlot(ServerPlayer player) {
        var inventory = player.getInventory().items;
        for (int i = 0; i < inventory.size(); i++) {
            if (!InventoryLock.isLocked(player, i) && inventory.get(i).isEmpty()) return i;
        }
        return -1;
    }

    static Result accept(ServerPlayer player, SettlementData.Town home, Errand e, String giver) {
        UUID me = Characters.id(player);
        if (!player.server.isSameThread() || !BUSY.isEmpty() || !BUSY.add(me)) return Result.CLOSED;
        try {
            Ask a = e.ask();
            Errands book = Errands.get(player.server);
            if (e.from() == null || e.to() == null || !at(player, home) || !home.settlement.id.equals(a.town())
                    || book.met(me, a.id()) || book.promised(me, a.id()) || a.done() != 0
                    || !a.stands(WorldCalendar.today(player.server))) return Result.CLOSED;
            SettlementData data = SettlementData.get(player.server);
            var to = data.town(e.from()).orElse(null);
            if (to == null || to.settlement.person(e.to()).isEmpty()) return Result.ADDRESS;
            long today = WorldCalendar.today(player.server);
            if (e.pay() <= 0 || CarryRoute.pay(book, to.settlement, to.settlement.person(e.to()).orElseThrow(), today)
                    < e.pay()) return Result.UNFUNDED;
            TagKey<Item> tag = EconomyData.tag(a.want()).orElse(null);
            Commodity c = DailyTick.goods.get(a.want()).orElse(null);
            if (tag == null || c == null || !CarryRoute.canDepart(data, book, today, home, to, c, a.amount()))
                return Result.RESERVED;
            int slot = emptySlot(player);
            if (slot < 0) return Result.PACK;
            var stores = ExileServices.stockpiles();
            ServerLevel level = player.serverLevel();
            int radius = SettlementData.TOWN_RADIUS;
            if (home.returning != null) return Result.RESERVED;
            ItemStack best = available(level, home, a.want(), true);
            if (best.getCount() < a.amount()) return Result.RESERVED;
            ItemStack test = stores.takeFixedNear(level, home.center, radius,
                    s -> ItemStack.isSameItemSameComponents(s, best), a.amount(), true);
            if (test.getCount() != a.amount() || !ordinary(test, tag, a.want())) return Result.RESERVED;
            StoreKeeping.observeOpening(level, home);
            ItemStack load = stores.takeFixedNear(level, home.center, radius,
                    s -> ItemStack.isSameItemSameComponents(s, test), a.amount(), false);
            if (load.isEmpty()) return Result.RESERVED;
            if (load.getCount() != a.amount() || !ItemStack.isSameItemSameComponents(test, load)
                    || !player.getInventory().getItem(slot).isEmpty()) {
                // A changing handler may return less than it simulated. Never issue a partial promise.
                ItemStack rest = stores.putFixedNear(level, home.center, radius, load, false);
                if (!rest.isEmpty()) {
                    home.returning = new Returning(a.want(), key(rest), rest.getCount());
                    moved(data, home, a.want(), -rest.getCount());
                }
                return Result.RESERVED;
            }
            player.getInventory().setItem(slot, load);
            player.getInventory().setChanged();
            moved(data, home, a.want(), -load.getCount());
            book.promise(me, e, giver, new Errands.Parcel(key(load), to.dimension, to.center.asLong(),
                    e.pay(), e.regard(), e.onDone()));
            return Result.ISSUED;
        } finally {
            BUSY.remove(me);
        }
    }

    private static ItemStack collect(ServerPlayer player, Errands.Promise p, TagKey<Item> tag) {
        var items = player.getInventory().items;
        java.util.Map<Item, Integer> counts = new java.util.LinkedHashMap<>();
        for (int slot = 0; slot < items.size(); slot++) {
            if (InventoryLock.isLocked(player, slot)) continue;
            ItemStack s = items.get(slot);
            if (!ordinary(s, tag, p.ask().want()) || p.parcel() != null && !key(s).equals(p.parcel().item())) continue;
            int n = counts.merge(s.getItem(), s.getCount(), Integer::sum);
            if (n >= p.ask().remaining() && p.ask().remaining() <= s.getMaxStackSize())
                return s.copyWithCount(p.ask().remaining());
        }
        return ItemStack.EMPTY;
    }

    static boolean ready(ServerPlayer player, Errands.Promise p) {
        return EconomyData.tag(p.ask().want()).map(t -> !collect(player, p, t).isEmpty()).orElse(false);
    }

    /** A promise is immutable. The offer additionally pins the ordinary item, space and pay shown now.
     * Legacy promises get an address and price here, but only a real receipt writes those terms. */
    record Quote(String item, String dimension, long destination, int units, int due, long pay) {}

    record Delivery(Result result, Quote quote, int stored) {
        static Delivery refused(Result why) { return new Delivery(why, null, 0); }
        static Delivery proposed(Quote offer) { return new Delivery(Result.QUOTED, offer, 0); }
    }

    static Delivery preview(ServerPlayer player, TownspersonEntity recipient, Errands.Promise promise) {
        return check(player, recipient, promise, null);
    }

    static Delivery handIn(ServerPlayer player, TownspersonEntity recipient, Errands.Promise promise, Quote offer) {
        if (offer == null) return Delivery.refused(Result.CLOSED);
        return check(player, recipient, promise, offer);
    }

    private static Delivery check(ServerPlayer player, TownspersonEntity recipient, Errands.Promise p, Quote agreed) {
        UUID me = Characters.id(player);
        if (!player.server.isSameThread() || !BUSY.isEmpty() || !BUSY.add(me)) return Delivery.refused(Result.CLOSED);
        try {
            ServerLevel level = player.serverLevel();
            Ask a = p.ask();
            Errands book = Errands.get(player.server);
            if (book.promises(me).get(a.id()) != p || book.met(me, a.id())
                    || !a.stands(WorldCalendar.today(player.server))) return Delivery.refused(Result.CLOSED);
            SettlementData data = SettlementData.get(player.server);
            var town = recipient.talkTown(level).orElse(null);
            Errands.Parcel terms = p.parcel();
            if (!at(player, town) || !recipient.isAlive() || recipient.level() != level
                    || !town.contains(level, recipient.blockPosition()) || !recipient.getUUID().equals(p.to())
                    || !town.settlement.id.equals(p.from()) || town.settlement.id.equals(a.town())
                    || terms != null && (!town.dimension.equals(terms.dimension())
                    || town.center.asLong() != terms.destination())) return Delivery.refused(Result.ADDRESS);
            Townsperson receiver = town.settlement.person(p.to()).orElse(null);
            if (receiver == null) return Delivery.refused(Result.ADDRESS);
            Commodity c = DailyTick.goods.get(a.want()).orElse(null);
            TagKey<Item> tag = EconomyData.tag(a.want()).orElse(null);
            if (c == null || tag == null || a.amount() <= 0 || a.done() < 0 || a.remaining() <= 0) return Delivery.refused(Result.CLOSED);
            // A legacy promise has no exemplar or quote. Select one plain variant from actual holdings,
            // and retain its historical capped price calculation. Never reissue stock on load.
            ItemStack batch = collect(player, p, tag);
            if (batch.isEmpty()) return Delivery.refused(Result.SHORT);
            ItemStack kind = batch.copyWithCount(1);
            long price = town.settlement.market.price(c, town.settlement.target(c));
            long pay = terms == null ? Math.min(CarryRoute.pay(book, town.settlement, receiver,
                    WorldCalendar.today(player.server)), Math.round((double) a.remaining() * price * (1 + 0.1 * a.stars())))
                    : terms.pay();
            if (pay <= 0 || receiver.purse < pay || Purse.balance(player) > Long.MAX_VALUE - pay)
                return Delivery.refused(Result.UNFUNDED);
            if (terms == null) terms = new Errands.Parcel(key(kind), town.dimension, town.center.asLong(),
                    pay, 2 + a.stars(), List.of());
            var stores = ExileServices.stockpiles();
            int radius = SettlementData.TOWN_RADIUS;
            int fit = batch.getCount() - stores.putFixedNear(level, town.center, radius, batch.copy(), true).getCount();
            if (fit <= 0 || fit > a.remaining()) return Delivery.refused(Result.FULL);
            Quote current = new Quote(key(kind), town.dimension, town.center.asLong(), fit, a.remaining(), pay);
            if (agreed == null) return Delivery.proposed(current);
            if (!agreed.equals(current)) return Delivery.refused(Result.CLOSED);
            // A slot can change after simulation. Only the part actually put away leaves the pack.
            StoreKeeping.observeOpening(level, town);
            ItemStack rest = stores.putFixedNear(level, town.center, radius, batch.copyWithCount(fit), false);
            int moved = fit - rest.getCount();
            if (moved <= 0) return Delivery.refused(Result.FULL);
            int left = moved;
            for (int i = 0; i < player.getInventory().items.size() && left > 0; i++) {
                if (InventoryLock.isLocked(player, i)) continue;
                ItemStack s = player.getInventory().items.get(i);
                if (!ItemStack.isSameItemSameComponents(s, kind)) continue;
                int n = Math.min(left, s.getCount());
                s.shrink(n);
                left -= n;
            }
            player.getInventory().setChanged();
            moved(data, town, a.want(), moved);
            if (moved < a.remaining()) {
                book.count(me, a.id(), moved, terms);
                return new Delivery(Result.PART, current, moved);
            }
            int regard = terms.regard();
            List<String> earned = terms.onDone();
            book.done(me, new Errand(a.withDone(a.amount()), p.from(), p.to(), pay, regard, p.penalty(),
                    0, 0, null, earned, p.onFailed()));
            TownHaggle.memory(receiver, me, town.settlement.day).helped = true;
            town.settlement.person(p.from()).ifPresent(giver -> TownHaggle.memory(giver, me, town.settlement.day).helped = true);
            receiver.purse -= pay;
            receiver.relationships.put(me, Regard.move(receiver.relationship(me), regard, 0, 0));
            Purse.add(player, pay);
            com.cybersicilian.exile_core.ledger.Diary.delivered(player, a, Component.literal(p.name()),
                    kind.getHoverName(), pay);
            return new Delivery(Result.RECEIVED, current, moved);
        } finally {
            BUSY.remove(me);
        }
    }
}
