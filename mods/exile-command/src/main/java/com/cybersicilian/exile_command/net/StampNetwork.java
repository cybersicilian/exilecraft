package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.command.StreetPlan;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.growth.Stamps;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile_command.role.growth.WorksBook;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The post's template tray (docs/plans/command-post-rts.md phase 7, #1925): the view asks for the buildings its town
 * may stamp, and stamps one centred on a ground spot, turned a quarter at a time ({@link Stamps}). The spot must be in
 * the post's sight, as every order is. The town's book comes back after each order, with what each template still
 * lacks in the stores. A capture order boxes a building on the town's ground and keeps a copy the tray offers after
 * the pack's ({@link TownTemplates}, #3188). Without Commons there is no town to build for.
 */
public final class StampNetwork {
    private StampNetwork() {}

    /** The most templates sent to a view. */
    public static final int MAX_ROWS = 128;

    /** Shortages by street length, after all open bills. Each index covers the whole line of lots. */
    public record Row(String id, String icon, int width, int depth, List<Integer> shortages, List<String> rooms) {
        public Row {
            shortages = List.copyOf(shortages);
            rooms = List.copyOf(rooms);
            if (shortages.size() != StreetPlan.LIMIT || width < 1 || depth < 1)
                throw new IllegalArgumentException("Incomplete template");
        }
        public int lacking() { return shortages.getFirst(); }
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Row::id,
                ByteBufCodecs.stringUtf8(128), Row::icon, ByteBufCodecs.VAR_INT, Row::width, ByteBufCodecs.VAR_INT, Row::depth,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(StreetPlan.LIMIT)), Row::shortages,
                ByteBufCodecs.stringUtf8(48).apply(ByteBufCodecs.list(8)), Row::rooms, Row::new);
    }

    /** Small outlines for the planning view. Detailed bills stay on demand. */
    public record Pin(String site, String blueprint, BlockPos origin, int width, int depth, BuildQueue.Mode mode) {
        static final StreamCodec<ByteBuf, Pin> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), Pin::site, ByteBufCodecs.stringUtf8(128), Pin::blueprint,
                BlockPos.STREAM_CODEC, Pin::origin, ByteBufCodecs.VAR_INT, Pin::width, ByteBufCodecs.VAR_INT, Pin::depth,
                ByteBufCodecs.VAR_INT.map(i -> BuildQueue.Mode.values()[i], BuildQueue.Mode::ordinal), Pin::mode, Pin::new);

        public BlockPos middle() { return origin.offset(width / 2, 0, depth / 2); }
    }

    public record Book(boolean town, List<Row> rows, UUID townId, List<Pin> pins, String feedback, int sites) implements CustomPacketPayload {
        public Book {
            rows = List.copyOf(rows);
            pins = List.copyOf(pins);
        }
        /** Prefer a plan the stores can afford. A captured or locked template need never be guessed from its name. */
        public int forRoom(String room) {
            int best = -1;
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                if (!row.rooms().contains(room)) continue;
                if (best < 0 || row.lacking() < rows.get(best).lacking()
                        || row.lacking() == rows.get(best).lacking()
                        && row.width() * row.depth() < rows.get(best).width() * rows.get(best).depth()) best = i;
            }
            return best;
        }
        public Book(boolean town, List<Row> rows) { this(town, rows, new UUID(0, 0), List.of(), "", 0); }
        Book reply(String message, int count) { return new Book(town, rows, townId, pins, message, count); }
        public static final Book NONE = new Book(false, List.of());
        public static final Type<Book> TYPE = new Type<>(ExileCommand.id("stamp_book"));
        public static final StreamCodec<ByteBuf, Book> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Book::town,
                Row.CODEC.apply(ByteBufCodecs.list(MAX_ROWS)), Book::rows, UUIDUtil.STREAM_CODEC, Book::townId,
                Pin.CODEC.apply(ByteBufCodecs.list(MAX_ROWS)), Book::pins,
                ByteBufCodecs.stringUtf8(24), Book::feedback, ByteBufCodecs.VAR_INT, Book::sites, Book::new);

        @Override public Type<Book> type() { return TYPE; }
    }

    /** Only endpoints are sent. The town recomputes the lots with the actual template and the current sight line. */
    public record Order(String id, BlockPos at, BlockPos end, int turns, boolean draft) implements CustomPacketPayload {
        public Order(String id, BlockPos at, BlockPos end, int turns) { this(id, at, end, turns, false); }
        public Order(String id, BlockPos at, int turns) { this(id, at, at, turns); }
        public static final Type<Order> TYPE = new Type<>(ExileCommand.id("stamp_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Order::id,
                BlockPos.STREAM_CODEC, Order::at, BlockPos.STREAM_CODEC, Order::end,
                ByteBufCodecs.VAR_INT, Order::turns, ByteBufCodecs.BOOL, Order::draft, Order::new);

        @Override public Type<Order> type() { return TYPE; }
    }

    /** Client to server: keep a copy of the building boxed between ground spots {@code a} and {@code b} (#3188). */
    public record Capture(BlockPos a, BlockPos b) implements CustomPacketPayload {
        public static final Type<Capture> TYPE = new Type<>(ExileCommand.id("stamp_capture"));
        public static final StreamCodec<ByteBuf, Capture> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Capture::a,
                BlockPos.STREAM_CODEC, Capture::b, Capture::new);

        @Override
        public Type<Capture> type() { return TYPE; }
    }

    static void register(PayloadRegistrar r) {
        r.playToServer(Capture.TYPE, Capture.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) capture(p, msg);
        }));
        r.playToClient(Book.TYPE, Book.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.stamps(msg)))
                .playToServer(Order.TYPE, Order.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) order(p, msg);
                }));
    }

    /** The post's town's templates, or {@link Book#NONE} without Commons or a town round the post. */
    public static Book book(ServerLevel level, BlockPos post) {
        if (!PostRules.commons()) return Book.NONE;
        Optional<CommonsTowns.View> town = Stamps.townAt(level, post);
        if (town.isEmpty()) return Book.NONE;
        var stock = Stamps.Inventory.of(level, town.get());
        List<Row> rows = new ArrayList<>();
        for (Stamps.Template t : Stamps.catalogue(level, town.get())) {
            if (rows.size() >= MAX_ROWS) break;
            var gaps = stock.shortages(level, t);
            if (!gaps.isEmpty()) rows.add(new Row(t.blueprint().id().toString(), t.blueprint().icon(),
                    t.first().size().getX(), t.first().size().getZ(), gaps,
                    t.blueprint().tags().stream().filter(k -> k.startsWith("room:") && k.length() <= 53)
                            .map(k -> k.substring(5)).sorted().limit(8).toList()));
        }
        return new Book(true, rows, town.get().id(), WorksBook.pins(level, town.get().id()), "", 0);
    }

    private static void order(ServerPlayer p, Order msg) {
        Sessions.Session s = Sessions.get(p);
        if (s == null || p.serverLevel().dimension() != s.dimension()) return;
        ServerLevel level = p.serverLevel();
        if (!PostRules.commons()) return;
        if (msg.id().isEmpty()) {
            PacketDistributor.sendToPlayer(p, book(level, s.post()));
            return;
        }
        var town = Stamps.townAt(level, s.post());
        boolean sign = town.isPresent() && CommonsBuilding.mayPlan(p, s, town.get());
        int count = sign ? stamp(p, s, msg, town.get()) : 0;
        if (count == 0) Cue.no(p, s.post(), Why.PLACE);
        var current = book(level, s.post());
        PacketDistributor.sendToPlayer(p, current.reply(!sign ? "rank" : count == 0 ? "blocked" : msg.draft() ? "drafted" : "planned", count));
    }

    /** Keeps a copy of the boxed building when the post can see both corners and the box is the town's. */
    private static void capture(ServerPlayer p, Capture msg) {
        Sessions.Session s = Sessions.get(p);
        if (s == null || p.serverLevel().dimension() != s.dimension() || !PostRules.commons()) return;
        ServerLevel level = p.serverLevel();
        Optional<CommonsTowns.View> town = Stamps.townAt(level, s.post());
        Lookout look = PostRules.lookout(level, p, s.post(), s.range());
        boolean sign = town.isPresent() && CommonsBuilding.mayPlan(p, s, town.get());
        boolean kept = sign && level.isLoaded(msg.a()) && level.isLoaded(msg.b()) && look.reachesBlock(level, msg.a().below()) && look.reachesBlock(level, msg.b().below())
                && com.cybersicilian.exile_command.role.growth.TownTemplates.get(level)
                        .capture(level, town.get(), msg.a(), msg.b(), Math.min(town.get().act(), 9)).isPresent();
        if (!kept) Cue.no(p, s.post(), Why.PLACE);
        PacketDistributor.sendToPlayer(p, book(level, s.post()).reply(!sign ? "rank" : kept ? "captured" : "uncopied", 0));
    }

    private static int stamp(ServerPlayer p, Sessions.Session s, Order msg, CommonsTowns.View town) {
        ServerLevel level = p.serverLevel();
        ResourceLocation id = ResourceLocation.tryParse(msg.id());
        if (id == null || !level.isLoaded(msg.at())) return 0;
        var template = Stamps.template(level, town, id);
        if (template.isEmpty()) return 0;
        Lookout look = PostRules.lookout(level, p, s.post(), s.range());
        return Stamps.street(level, town, template.get(), msg.turns(), new StreetPlan.Lot(msg.at().getX(), msg.at().getZ()),
                new StreetPlan.Lot(msg.end().getX(), msg.end().getZ()), pos -> look.reachesBlock(level, pos), msg.draft());
    }
}
