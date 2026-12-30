package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile.rules.folk.Haggle;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Haggling at the shop counter (#2280): on an offer's card the customer asks for so many percent off, and the trader
 * takes it, counters once, refuses, or takes offence ({@link Haggle}). Core carries the ask and the answer and knows
 * no trader: a town mod's townsfolk answer through a {@link Trader}, which also writes the agreed price into the
 * window's offers. A window no trader keeps (a villager, a peddler) has fixed prices and shows no haggle line.
 */
public final class Haggling {
    /** The most a customer can ask off, percent. */
    public static final int MOST = 50;
    /** {@link Terms} marks: the offer can be haggled, or never can (they buy it from you, or it is not theirs to price). */
    public static final int OPEN = 0, SHUT = -1;

    /** Negative terms below SHUT preserve the agreed discount while a second round is available. */
    public static int settled(int percent, boolean again) {
        return again ? SHUT - percent : percent;
    }

    public static boolean negotiable(int term) { return term == OPEN || term < SHUT; }
    public static int discount(int term) { return term < SHUT ? SHUT - term : Math.max(0, term); }

    private static final List<Trader> TRADERS = new CopyOnWriteArrayList<>();

    private Haggling() {}

    /** Whose prices can be talked down. The first trader that {@link #keeps} a window answers for it. */
    public interface Trader {
        boolean keeps(ServerPlayer p, MerchantMenu m);

        /**
         * Where each offer stands with this customer: {@link #OPEN}, {@link #SHUT}, or the percent off already agreed
         * this visit.
         */
        int[] terms(ServerPlayer p, MerchantMenu m);

        /**
         * The trader's answer to {@code percent} off the offer at {@code offer}. A deal taken is written into the
         * window's offers by the trader before it returns; goodwill lost to an offence is the trader's to keep.
         */
        Haggle.Reply ask(ServerPlayer p, MerchantMenu m, int offer, int percent);
    }

    public static void answer(Trader trader) {
        TRADERS.add(java.util.Objects.requireNonNull(trader));
    }

    static Optional<Trader> trader(ServerPlayer p, MerchantMenu m) {
        for (Trader t : TRADERS) if (t.keeps(p, m)) return Optional.of(t);
        return Optional.empty();
    }

    /** Client to server: ask for {@code percent} off the offer at {@code offer}. */
    public record Ask(int offer, int percent) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(id("haggle_ask"));
        public static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.of(
                (b, a) -> { b.writeVarInt(a.offer); b.writeVarInt(a.percent); },
                b -> new Ask(b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: whether this window's prices can be talked down, and where each offer stands. */
    public record Terms(int containerId, boolean haggles, int[] agreed) implements CustomPacketPayload {
        public static final Type<Terms> TYPE = new Type<>(id("haggle_terms"));
        public static final StreamCodec<FriendlyByteBuf, Terms> CODEC = StreamCodec.of(
                (b, t) -> { b.writeVarInt(t.containerId); b.writeBoolean(t.haggles); b.writeVarIntArray(t.agreed); },
                b -> new Terms(b.readVarInt(), b.readBoolean(), b.readVarIntArray()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        /** {@link #OPEN}, {@link #SHUT} or the percent agreed for one offer. */
        public int at(int offer) {
            return !haggles || offer < 0 || offer >= agreed.length ? SHUT : agreed[offer];
        }
    }

    /**
     * Server to client: the trader's answer to an ask, with the window's offers as they now stand (a deal taken
     * changed one).
     */
    public record Answered(int containerId, int offer, int answer, int percent, MerchantOffers offers)
            implements CustomPacketPayload {
        public static final Type<Answered> TYPE = new Type<>(id("haggle_answered"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Answered> CODEC = StreamCodec.of(
                (b, a) -> {
                    b.writeVarInt(a.containerId);
                    b.writeVarInt(a.offer);
                    b.writeVarInt(a.answer);
                    b.writeVarInt(a.percent);
                    MerchantOffers.STREAM_CODEC.encode(b, a.offers);
                },
                b -> new Answered(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                        MerchantOffers.STREAM_CODEC.decode(b)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public Haggle.Answer said() {
            Haggle.Answer[] all = Haggle.Answer.values();
            return all[Math.max(0, Math.min(all.length - 1, answer))];
        }
    }

    /** What the client last heard for the window it has open; read by the shop screen. */
    public static final class ClientState {
        private static volatile Terms terms = new Terms(-1, false, new int[0]);
        private static volatile Answered answered;

        private ClientState() {}

        public static Terms terms(int containerId) {
            Terms t = terms;
            return t.containerId == containerId ? t : new Terms(containerId, false, new int[0]);
        }

        /** The trader's last answer in this window, or null. */
        public static Answered answered(int containerId) {
            Answered a = answered;
            return a != null && a.containerId == containerId ? a : null;
        }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Ask.TYPE, Ask.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) CounterTrade.menu(p).ifPresent(m -> ask(p, m, msg.offer, msg.percent));
                }))
                .playToClient(Terms.TYPE, Terms.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientState.terms = msg))
                .playToClient(Answered.TYPE, Answered.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    ClientState.answered = msg;
                    if (ctx.player().containerMenu instanceof MerchantMenu m && m.containerId == msg.containerId) {
                        m.setOffers(msg.offers);
                    }
                })));
    }

    /**
     * Puts the ask to the window's trader and tells the client the answer; empty where nobody haggles, the offer is
     * not one to haggle over, or a deal on it already stands.
     */
    public static Optional<Haggle.Reply> ask(ServerPlayer p, MerchantMenu m, int offer, int percent) {
        Optional<Trader> trader = trader(p, m);
        if (trader.isEmpty() || offer < 0 || offer >= m.getOffers().size()) return Optional.empty();
        int[] terms = trader.get().terms(p, m);
        if (offer >= terms.length || !negotiable(terms[offer]) || m.getOffers().get(offer).isOutOfStock()) return Optional.empty();
        Haggle.Reply reply = trader.get().ask(p, m, offer, Math.max(1, Math.min(MOST, percent)));
        ToClient.send(p, new Answered(m.containerId, offer, reply.answer().ordinal(), reply.percent(), m.getOffers()));
        m.broadcastChanges();
        CounterTrade.sendQuotes(p, m);   // and the terms with them
        return Optional.of(reply);
    }

    /** Where each offer in the window stands with this customer ({@link Trader#terms}); empty where nobody haggles. */
    public static Optional<int[]> terms(ServerPlayer p, MerchantMenu m) {
        return trader(p, m).map(t -> t.terms(p, m));
    }

    /** The window's terms to the client, sent with every round of quotes. */
    static void sendTerms(ServerPlayer p, MerchantMenu m) {
        Optional<Trader> trader = trader(p, m);
        ToClient.send(p, trader.isPresent() ? new Terms(m.containerId, true, trader.get().terms(p, m))
                : new Terms(m.containerId, false, new int[0]));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }
}
