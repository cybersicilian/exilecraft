package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import com.cybersicilian.exile_core.skills.TradePerks;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Selling and bartering at the shop counter ({@link ShopCounter}). The client moves goods on and off the counter,
 * sells it (or one stack straight from the inventory), and asks for quotes: what the merchant pays for each stack
 * in the inventory and on the counter, and which are market goods or marked goods this merchant turns away. Quotes
 * come from the server because prices do (town markets, {@link ShopValues}).
 */
public final class CounterTrade {
    /**
     * Quote kinds: the merchant won't buy it, buys it, it's a market good (privileged), or it bears an owner's mark and
     * this is an honest merchant ({@link ShopValues#refuses}: only a fence buys it).
     */
    public static final byte NONE = 0, BUYS = 1, MARKET = 2, MARKED = 3;
    /** Quotes cover menu slots 3 to 47: the inventory, then the counter. */
    public static final int QUOTED = 45, FIRST_QUOTED = 3;

    private CounterTrade() {}

    /**
     * Whose counter this is, told what was dealt over it (#2508): a town mod's townsfolk move their regard by the
     * deal's worth and keep goods given to them. The first party that {@link #keeps} a window answers for it.
     */
    public interface Party {
        boolean keeps(ServerPlayer p, MerchantMenu m);

        /** The counter (or one stack) sold for {@code copper}, offers and market buyers together. */
        void sold(ServerPlayer p, MerchantMenu m, long copper);

        /** A stack given for nothing, worth {@code worth} at the merchant's quote: keep what fits (shrinking it). */
        void given(ServerPlayer p, MerchantMenu m, ItemStack stack, long worth);
    }

    private static final java.util.List<Party> PARTIES = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Server thread only: true while the counter sells, so an offer's own trade hook leaves the regard to {@link Party#sold}. */
    private static boolean counting;

    public static void answer(Party party) {
        PARTIES.add(java.util.Objects.requireNonNull(party));
    }

    /** Whether the counter is selling right now (an offer trade within it is part of a counter deal). */
    public static boolean counting() {
        return counting;
    }

    static Optional<Party> party(ServerPlayer p, MerchantMenu m) {
        for (Party party : PARTIES) if (party.keeps(p, m)) return Optional.of(party);
        return Optional.empty();
    }

    /** Client to server: shift-click: an inventory stack onto the counter, or a counter stack back. */
    public record Move(int slot) implements CustomPacketPayload {
        public static final Type<Move> TYPE = new Type<>(id("counter_move"));
        public static final StreamCodec<FriendlyByteBuf, Move> CODEC =
                StreamCodec.of((b, m) -> b.writeVarInt(m.slot), b -> new Move(b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: sell what's on the counter ({@code sell}) or take it all back. */
    public record Settle(boolean sell) implements CustomPacketPayload {
        public static final Type<Settle> TYPE = new Type<>(id("counter_settle"));
        public static final StreamCodec<FriendlyByteBuf, Settle> CODEC =
                StreamCodec.of((b, s) -> b.writeBoolean(s.sell), b -> new Settle(b.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: give what's on the counter for nothing (a donation: regard, never coin). */
    public record Donate() implements CustomPacketPayload {
        public static final Type<Donate> TYPE = new Type<>(id("counter_donate"));
        public static final StreamCodec<FriendlyByteBuf, Donate> CODEC = StreamCodec.unit(new Donate());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: sell one inventory stack now (ctrl-click), skipping the counter. */
    public record SellNow(int slot) implements CustomPacketPayload {
        public static final Type<SellNow> TYPE = new Type<>(id("counter_sell_now"));
        public static final StreamCodec<FriendlyByteBuf, SellNow> CODEC =
                StreamCodec.of((b, s) -> b.writeVarInt(s.slot), b -> new SellNow(b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: the inventory or counter changed; send fresh quotes. */
    public record Ask() implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(id("counter_ask"));
        public static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.unit(new Ask());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: per quoted slot, the copper the merchant pays for the stack and its kind. */
    public record Quotes(int containerId, long[] copper, byte[] kind, long changed) implements CustomPacketPayload {
        public static final Type<Quotes> TYPE = new Type<>(id("counter_quotes"));
        static final long ALL = (1L << QUOTED) - 1;
        public static final StreamCodec<FriendlyByteBuf, Quotes> CODEC = StreamCodec.of(Quotes::write, Quotes::read);

        public Quotes(int containerId, long[] copper, byte[] kind) {
            this(containerId, copper, kind, ALL);
        }

        private static void write(FriendlyByteBuf b, Quotes q) {
            b.writeVarInt(q.containerId);
            b.writeLong(q.changed);
            for (int i = 0; i < QUOTED; i++) if ((q.changed & (1L << i)) != 0) {
                b.writeVarLong(q.copper[i]);
                b.writeByte(q.kind[i]);
            }
        }

        private static Quotes read(FriendlyByteBuf b) {
            int id = b.readVarInt();
            long mask = b.readLong();
            if ((mask & ~ALL) != 0) throw new IllegalArgumentException("invalid quote slots");
            long[] copper = new long[QUOTED];
            byte[] kind = new byte[QUOTED];
            for (int i = 0; i < QUOTED; i++) if ((mask & (1L << i)) != 0) {
                copper[i] = b.readVarLong();
                kind[i] = b.readByte();
            }
            return new Quotes(id, copper, kind, mask);
        }

        Quotes since(Quotes last) {
            if (last == null || last.containerId != containerId) return this;
            long mask = 0;
            for (int i = 0; i < QUOTED; i++) {
                if (last.copper[i] != copper[i] || last.kind[i] != kind[i]) mask |= 1L << i;
            }
            return new Quotes(containerId, copper, kind, mask);
        }

        Quotes applyTo(Quotes last) {
            if (changed == ALL) return this;
            if (last.containerId != containerId || last.copper.length != QUOTED) return last;
            long[] values = last.copper.clone();
            byte[] kinds = last.kind.clone();
            for (int i = 0; i < QUOTED; i++) if ((changed & (1L << i)) != 0) {
                values[i] = copper[i];
                kinds[i] = kind[i];
            }
            return new Quotes(containerId, values, kinds);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        /** Copper for one menu slot's stack (0 when not quoted). */
        public long copperAt(int menuSlot) {
            int i = menuSlot - FIRST_QUOTED;
            return i >= 0 && i < copper.length ? copper[i] : 0;
        }

        public byte kindAt(int menuSlot) {
            int i = menuSlot - FIRST_QUOTED;
            return i >= 0 && i < kind.length ? kind[i] : NONE;
        }
    }

    /** The latest quotes the client received; read by the shop screen. */
    public static final class ClientQuotes {
        private static final Quotes EMPTY = new Quotes(-1, new long[QUOTED], new byte[QUOTED]);
        private static volatile Quotes last = EMPTY;

        private ClientQuotes() {}

        public static Quotes get(int containerId) {
            Quotes q = last;
            return q.containerId == containerId ? q : EMPTY;
        }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Move.TYPE, Move.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) menu(p).ifPresent(m -> move(p, m, msg.slot));
                }))
                .playToServer(Settle.TYPE, Settle.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) menu(p).ifPresent(m -> settle(p, m, msg.sell));
                }))
                .playToServer(Donate.TYPE, Donate.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) menu(p).ifPresent(m -> donate(p, m));
                }))
                .playToServer(SellNow.TYPE, SellNow.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) menu(p).ifPresent(m -> sellNow(p, m, msg.slot));
                }))
                .playToServer(Ask.TYPE, Ask.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) menu(p).ifPresent(m -> sendQuotes(p, m));
                }))
                .versioned("2").playToClient(Quotes.TYPE, Quotes.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientQuotes.last = msg.applyTo(ClientQuotes.last))));
    }

    static Optional<MerchantMenu> menu(ServerPlayer p) {
        return p.containerMenu instanceof MerchantMenu m && m.stillValid(p) ? Optional.of(m) : Optional.empty();
    }

    static boolean isInventory(int slot) {
        return slot >= FIRST_QUOTED && slot < ShopCounter.FIRST;
    }

    /** An inventory stack onto the counter (as much as fits), or a counter stack back into the inventory. */
    public static void move(ServerPlayer p, MerchantMenu m, int slot) {
        if (slot < 0 || slot >= m.slots.size()) return;
        Slot from = m.getSlot(slot);
        if (!from.hasItem()) return;
        if (isInventory(slot)) {
            if (ShopValues.refuses(p, m, from.getItem())) ShopValues.refused(p, from.getItem());
            from.set(((SimpleContainer) ShopCounter.of(m)).addItem(from.getItem().copy()));
        } else if (ShopCounter.isCounter(slot)) {
            ItemStack s = from.getItem().copy();
            p.getInventory().add(s);
            from.set(s);
        }
        after(p, m, 0);
    }

    /** Sells the counter (what won't sell stays on it), or gives it all back. */
    public static long settle(ServerPlayer p, MerchantMenu m, boolean sell) {
        long paid = 0;
        if (sell) paid = dealt(p, m, () -> sellCounter(p, m));
        else ShopCounter.giveBack(p, ShopCounter.of(m));
        after(p, m, paid);
        return paid;
    }

    /** Sells one inventory stack straight away. */
    public static long sellNow(ServerPlayer p, MerchantMenu m, int slot) {
        if (!isInventory(slot)) return 0;
        Slot s = m.getSlot(slot);
        ItemStack stack = s.getItem().copy();
        long paid = dealt(p, m, () -> ShopValues.sell(p, m, stack));
        s.set(stack);
        after(p, m, paid);
        return paid;
    }

    /** A counter sale, told to the window's party once for its whole worth. */
    private static long dealt(ServerPlayer p, MerchantMenu m, java.util.function.LongSupplier sale) {
        boolean outer = counting;
        counting = true;
        long paid;
        try {
            paid = sale.getAsLong();
        } finally {
            counting = outer;
        }
        long worth = paid;
        if (worth > 0 && !outer) party(p, m).ifPresent(party -> party.sold(p, m, worth));
        return worth;
    }

    /**
     * Gives the counter's goods for nothing (Millénaire's donation, #2508): each stack the merchant would buy goes to
     * its party at its quote, what it won't keep stays on the counter. Nothing moves in a window no party keeps, or
     * for marked goods.
     */
    public static long donate(ServerPlayer p, MerchantMenu m) {
        Optional<Party> party = party(p, m);
        if (party.isEmpty()) return 0;
        Container counter = ShopCounter.of(m);
        long given = 0;
        for (int i = 0; i < counter.getContainerSize(); i++) {
            ItemStack s = counter.getItem(i).copy();
            if (s.isEmpty() || ShopPrice.marked(s) || Purse.value(s) > 0) continue;
            long worth = ShopValues.quote(p, m, s).map(ShopValues.Quote::copper).orElse(0L);
            if (worth <= 0) continue;
            int before = s.getCount();
            party.get().given(p, m, s, worth);
            given += worth * (before - s.getCount()) / before;
            counter.setItem(i, s);
        }
        m.broadcastChanges();
        sendQuotes(p, m);
        return given;
    }

    static long sellCounter(ServerPlayer p, MerchantMenu m) {
        Container counter = ShopCounter.of(m);
        long paid = 0;
        for (int i = 0; i < counter.getContainerSize(); i++) {
            ItemStack s = counter.getItem(i).copy();
            if (s.isEmpty()) continue;
            paid += ShopValues.sell(p, m, s);
            counter.setItem(i, s);
        }
        return paid;
    }

    /**
     * The barter half of buying (Ian, 2026-11-29: buy and sell in one deal, coins fill the gap): before a buy, the
     * counter is sold and its credit goes to the purse, which then pays. Goods the offer itself asks for (the book
     * for an enchanted book) go back to the inventory first so they pay as goods. Nothing is sold when the counter
     * and the purse together still can't cover the buy. Returns the conditional concession in copper, or -1 to refuse the deal.
     */
    static long barter(ServerPlayer p, MerchantMenu m, MerchantOffer offer) {
        Container counter = ShopCounter.of(m);
        if (offer.isOutOfStock()) return -1;
        if (counter.isEmpty() || ShopPrice.buysFromPlayer(offer)) return 0;
        for (int i = 0; i < counter.getContainerSize(); i++) {
            ItemStack s = counter.getItem(i);
            for (ShopPrice.Good g : ShopPrice.goods(offer)) {
                if (!s.isEmpty() && g.cost().test(s)) p.getInventory().placeItemBackInInventory(counter.removeItemNoUpdate(i));
            }
        }
        long credit = 0;
        boolean goodsOnly = true;
        for (int i = 0; i < counter.getContainerSize(); i++) {
            if (Purse.value(counter.getItem(i)) > 0) goodsOnly = false;
            credit += ShopValues.quote(p, m, counter.getItem(i)).map(ShopValues.Quote::copper).orElse(0L);
        }
        long price = ShopPrice.coins(offer);
        long boosted = credit + (goodsOnly ? TradePerks.cover(price, credit, TradePerks.barterCredit(p, credit)) : 0);
        if (!ShopPrice.affordable(offer, p.getInventory(), Purse.balance(p) + boosted)) return -1;
        long sold = dealt(p, m, () -> sellCounter(p, m));
        long bonus = goodsOnly ? TradePerks.cover(price, sold, TradePerks.barterCredit(p, sold)) : 0;
        return bonus;
    }

    /** After a counter change: the coin sound when something sold, offer uses, slots and quotes to the client. */
    static void after(ServerPlayer p, MerchantMenu m, long paid) {
        if (paid > 0) {
            p.playNotifySound(SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.6F, 1.5F + p.getRandom().nextFloat() * 0.3F);
            Shop.sendUses(p, m);
        }
        m.broadcastChanges();
        sendQuotes(p, m);
    }

    // Server thread. A reopened menu always gets a full baseline even if its numeric id wrapped.
    private static final Map<MerchantMenu, Quotes> SENT = new WeakHashMap<>();

    public static void sendQuotes(ServerPlayer p, MerchantMenu m) {
        // Buyers can depend on the market, perks and other inventory slots. Reuse exact stacks only
        // inside this pass. Only self-contained vanilla bids can survive a refresh, never settlement.
        var priced = new IdentityHashMap<Item, Integer>();
        var offers = new CounterOffers(m);
        long[] copper = new long[QUOTED];
        byte[] kind = new byte[QUOTED];
        for (int i = 0; i < QUOTED; i++) {
            int slot = FIRST_QUOTED + i;
            if (slot >= m.slots.size()) break;
            ItemStack stack = m.getSlot(slot).getItem();
            if (stack.isEmpty()) continue;
            Integer previous = priced.put(stack.getItem(), i);
            if (previous != null && ItemStack.matches(stack, m.getSlot(FIRST_QUOTED + previous).getItem())) {
                copper[i] = copper[previous];
                kind[i] = kind[previous];
                continue;
            }
            Optional<ShopValues.Quote> q = ShopValues.quote(p, m, stack, offers, i);
            copper[i] = q.map(ShopValues.Quote::copper).orElse(0L);
            kind[i] = q.isPresent() ? q.get().market() ? MARKET : BUYS : ShopValues.refuses(p, m, stack) ? MARKED : NONE;
        }
        Quotes current = new Quotes(m.containerId, copper, kind);
        Quotes update = current.since(SENT.get(m));
        if (!SENT.containsKey(m)) com.cybersicilian.exile_core.skills.MarketBook.offers(p,m);
        if (update.changed != 0 && ToClient.send(p, update)) {
            if (com.cybersicilian.exile_core.skills.MarketBook.keeps(p)) {
                for (int i=0; i<QUOTED && FIRST_QUOTED+i<m.slots.size(); i++)
                    // A counter may only bid for part of a stack. Use a single or the actual sale quantity.
                    if (copper[i]>0 && (kind[i]==MARKET || kind[i]==BUYS) && m.getSlot(FIRST_QUOTED+i).getItem().getCount()==1)
                        com.cybersicilian.exile_core.skills.MarketBook.record(p,m.getSlot(FIRST_QUOTED+i).getItem(),copper[i],false);
            }
            SENT.put(m,current);
        }
        Haggling.sendTerms(p, m);   // whether prices here can be talked down (#2280)
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }
}
