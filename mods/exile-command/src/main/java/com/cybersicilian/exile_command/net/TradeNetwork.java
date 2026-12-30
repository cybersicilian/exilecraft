package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTrade;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Trade orders from the post (docs/plans/command-post-rts.md phase 8, #1926): the view asks for its town's goods, and
 * sets how much of one the town keeps back from trade along its links (its keep level, Commons'
 * {@code Settlement.setKeep}). The town's book comes back after each order. Without Commons there is no town to trade.
 */
public final class TradeNetwork {
    private TradeNetwork() {}

    /** The most goods sent to a view. */
    public static final int MAX_ROWS = TownView.MAX_GOODS;
    /** A keep level that holds every unit back (Commons' {@code Settlement.KEEP_ALL}): the good is not traded away. */
    public static final int KEEP_ALL = 1_000_000;

    /**
     * One good as the trade page lists it: its id, an item that stands for it ("" for none), what the stores hold,
     * what the town wants (its target), its keep level (0 for none), and what went out and came in along its links on
     * the last day.
     */
    public record Row(String good, String icon, int stock, int target, int keep, int sent, int got, int reserve, int supply, int incomingTenths) {
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.of((buf, r) -> {
            ByteBufCodecs.stringUtf8(64).encode(buf, r.good);
            ByteBufCodecs.stringUtf8(128).encode(buf, r.icon);
            ByteBufCodecs.VAR_INT.encode(buf, r.stock);
            ByteBufCodecs.VAR_INT.encode(buf, r.target);
            ByteBufCodecs.VAR_INT.encode(buf, r.keep);
            ByteBufCodecs.VAR_INT.encode(buf, r.sent);
            ByteBufCodecs.VAR_INT.encode(buf, r.got);
            ByteBufCodecs.VAR_INT.encode(buf, r.reserve);
            ByteBufCodecs.VAR_INT.encode(buf, r.supply);
            ByteBufCodecs.VAR_INT.encode(buf, r.incomingTenths);
        }, buf -> new Row(ByteBufCodecs.stringUtf8(64).decode(buf), ByteBufCodecs.stringUtf8(128).decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf)));
    }

    public record Authority(boolean maySign, boolean stale) {
        static final StreamCodec<ByteBuf, Authority> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Authority::maySign, ByteBufCodecs.BOOL, Authority::stale, Authority::new);
    }

    /** Server to client: town goods, linked towns (-1 for no town), and the result at this desk. */
    public record Book(int links, int tolled, int closed, boolean linked, Authority authority, List<Row> rows)
            implements CustomPacketPayload {
        public Book(int links, int tolled, int closed, boolean linked, boolean maySign, List<Row> rows) {
            this(links, tolled, closed, linked, new Authority(maySign, false), rows);
        }
        public boolean maySign() { return authority.maySign(); }
        public boolean stale() { return authority.stale(); }
        Book refresh() { return new Book(links, tolled, closed, linked, new Authority(maySign(), true), rows); }
        public static final Book NONE = new Book(-1, 0, 0, false, false, List.of());
        public static final Type<Book> TYPE = new Type<>(ExileCommand.id("trade_book"));
        public static final StreamCodec<ByteBuf, Book> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Book::links,
                ByteBufCodecs.VAR_INT, Book::tolled, ByteBufCodecs.VAR_INT, Book::closed,
                ByteBufCodecs.BOOL, Book::linked, Authority.CODEC, Book::authority,
                Row.CODEC.apply(ByteBufCodecs.list(MAX_ROWS)), Book::rows, Book::new);

        @Override
        public Type<Book> type() { return TYPE; }
    }

    /** Client to server: set {@code good}'s keep level to {@code keep} units (0 clears it); an empty good only asks for the book. */
    public record Order(String good, int keep, int expected) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(ExileCommand.id("trade_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(64), Order::good,
                ByteBufCodecs.VAR_INT, Order::keep, ByteBufCodecs.VAR_INT, Order::expected, Order::new);

        @Override
        public Type<Order> type() { return TYPE; }
    }

    static void register(PayloadRegistrar r) {
        r.playToClient(Book.TYPE, Book.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.trade(msg)))
                .playToServer(Order.TYPE, Order.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) order(p, msg);
                }));
    }

    /** The post's town's trade book, or {@link Book#NONE} without Commons or a town round the post. */
    public static Book book(ServerPlayer player, BlockPos post) {
        if (!ModList.get().isLoaded("exile_commons")) return Book.NONE;
        return CommonsTrade.book(player, post).orElse(Book.NONE);
    }

    private static void order(ServerPlayer p, Order msg) {
        Sessions.Session s = Sessions.get(p);
        if (s == null || p.serverLevel().dimension() != s.dimension()) return;
        if (p.distanceToSqr(s.post().getCenter()) > (Sessions.REACH + 1) * (Sessions.REACH + 1)) return;
        boolean accepted = msg.good().isEmpty() || PostRules.commons() && PostRules.civic(p, s)
                && CommonsTrade.setKeep(p, s.post(), msg.good(), msg.keep(), msg.expected());
        if (!accepted) Cue.no(p, Why.CHOOSE);
        Book latest = book(p, s.post());
        PacketDistributor.sendToPlayer(p, accepted ? latest : latest.refresh());
    }
}
