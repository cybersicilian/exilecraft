package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.command.StreetPlan;
import com.cybersicilian.exile.rules.command.MaterialBill;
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

    public record Timber(String wood, List<Integer> gaps, int logs, int stone, int standing, int quarry) {
        public Timber(String wood, List<Integer> gaps) { this(wood, gaps, 0, 0, 0, 0); }
        public String species() { return MaterialBill.species(wood); }
        public boolean masonry() { return wood.endsWith("_stone"); }

        public Timber {
            gaps = List.copyOf(gaps);
            if (logs < 0 || stone < 0 || standing < 0 || quarry < 0)
                throw new IllegalArgumentException("Invalid material estimate");
            if (gaps.size() != StreetPlan.LIMIT) throw new IllegalArgumentException("Incomplete timber bill");
        }

        static final StreamCodec<ByteBuf, Timber> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(32), Timber::wood,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(StreetPlan.LIMIT)), Timber::gaps,
                ByteBufCodecs.VAR_INT, Timber::logs, ByteBufCodecs.VAR_INT, Timber::stone,
                ByteBufCodecs.VAR_INT, Timber::standing, ByteBufCodecs.VAR_INT, Timber::quarry, Timber::new);
    }

    /** Shortages by street length, after all open bills. Each index covers the whole line of lots. */
    public record Row(String id, String icon, int width, int depth, List<Integer> shortages, List<String> rooms, List<Timber> options) {
        public Row(String id, String icon, int width, int depth, List<Integer> shortages, List<String> rooms) {
            this(id, icon, width, depth, shortages, rooms, List.of());
        }
        public Row {
            options = List.copyOf(options);
            if (options.size() > 16) throw new IllegalArgumentException("Too many timbers");
            shortages = List.copyOf(shortages);
            rooms = List.copyOf(rooms);
            if (shortages.size() != StreetPlan.LIMIT || width < 1 || depth < 1)
                throw new IllegalArgumentException("Incomplete template");
        }
        public int lacking() { return shortages.getFirst(); }
        /** Keep species buttons in place when a fresh survey changes the recommendation. */
        public List<String> species() { return options.stream().map(Timber::species).distinct().sorted().toList(); }
        public String choose(String species, boolean masonry) {
            String id = species + (masonry ? "_stone" : "");
            return options.stream().anyMatch(t -> t.wood().equals(id)) ? id : material(species).wood();
        }
        public Timber material(String preferred) {
            if (options.isEmpty()) return new Timber("", shortages);
            for (var option : options) if (option.wood().equals(preferred)) return option;
            return options.getFirst();
        }

        private static final StreamCodec<ByteBuf, Row> BASE = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Row::id,
                ByteBufCodecs.stringUtf8(128), Row::icon, ByteBufCodecs.VAR_INT, Row::width, ByteBufCodecs.VAR_INT, Row::depth,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(StreetPlan.LIMIT)), Row::shortages,
                ByteBufCodecs.stringUtf8(48).apply(ByteBufCodecs.list(8)), Row::rooms, Row::new);
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(BASE, r -> r,
                Timber.CODEC.apply(ByteBufCodecs.list(16)), Row::options, (r, options) ->
                        new Row(r.id, r.icon, r.width, r.depth, r.shortages, r.rooms, options));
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
    public record Order(String id, BlockPos at, BlockPos end, int turns, boolean draft, String timber) implements CustomPacketPayload {
        public Order(String id, BlockPos at, BlockPos end, int turns, boolean draft) { this(id, at, end, turns, draft, ""); }
        public Order(String id, BlockPos at, BlockPos end, int turns) { this(id, at, end, turns, false); }
        public Order(String id, BlockPos at, int turns) { this(id, at, at, turns); }
        public static final Type<Order> TYPE = new Type<>(ExileCommand.id("stamp_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Order::id,
                BlockPos.STREAM_CODEC, Order::at, BlockPos.STREAM_CODEC, Order::end,
                ByteBufCodecs.VAR_INT, Order::turns, ByteBufCodecs.BOOL, Order::draft, ByteBufCodecs.stringUtf8(32), Order::timber, Order::new);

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
        r.optional().playToClient(PlanCosts.TYPE, PlanCosts.CODEC, (m, ctx) -> ctx.enqueueWork(() -> ClientBridge.costs(m)));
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
        return book(level, post, null);
    }

    private static Book book(ServerLevel level, BlockPos post, List<PlanCosts.Quote> quotes) {
        if (!PostRules.commons()) return Book.NONE;
        Optional<CommonsTowns.View> town = Stamps.townAt(level, post);
        if (town.isEmpty()) return Book.NONE;
        var stock = Stamps.Inventory.of(level, town.get());
        List<Row> rows = new ArrayList<>();
        var local = localTimber(level, town.get());
        local.replaceAll(stock::timber);
        var mines = town.get().districts().all().stream().filter(d ->
                d.kind == com.cybersicilian.exile.rules.district.DistrictKind.MINE && !d.paused()).toList();
        int budget = 2048 / Math.max(1, mines.size());
        int pit = stock.stone(mines.stream().mapToInt(d ->
                com.cybersicilian.exile_command.role.work.Mining.stone(level, d, budget)).sum());
        for (Stamps.Template t : Stamps.catalogue(level, town.get())) {
            if (rows.size() >= MAX_ROWS) break;
            var options = new ArrayList<Timber>();
            var scores = new java.util.HashMap<String, Long>();
            if (t.blueprint().tags().contains("local_timber")) {
                for (var choice : Stamps.choices(t, town.get().act())) {
                    var stage = com.cybersicilian.exile_command.role.growth.Fittings.steps(
                            level,choice.blueprint(),choice.variant(),choice.first());
                    if (stage.isEmpty()) continue;
                    var cost = stage.get().cost();
                    var lack = stock.shortages(cost);
                    PlanCosts.append(quotes,choice,cost,stock);
                    String wood = choice.variant().name();
                    var timber = Stamps.timberShortage(choice, stock, cost);
                    scores.put(wood, TimberFit.cost(lack.getFirst() - timber.blocks(), timber.logs(),
                            local.getOrDefault(MaterialBill.species(wood), 0), timber.stone(), pit));
                    options.add(new Timber(wood, lack, timber.logs(), timber.stone(),
                            local.getOrDefault(MaterialBill.species(wood), 0), pit));
                }
                if (options.isEmpty()) continue;
                options.sort(java.util.Comparator.comparingLong((Timber o) -> scores.get(o.wood()))
                        .thenComparingInt(o -> -local.getOrDefault(MaterialBill.species(o.wood()), 0)));
            }
            var gaps = options.isEmpty() ? stock.shortages(level, t) : options.getFirst().gaps();
            if (!gaps.isEmpty()) rows.add(new Row(t.blueprint().id().toString(), t.blueprint().icon(),
                    t.first().size().getX(), t.first().size().getZ(), gaps,
                    t.blueprint().tags().stream().filter(k -> k.startsWith("room:") && k.length() <= 53)
                            .map(k -> k.substring(5)).sorted().limit(8).toList(), options));
        }
        return new Book(true, rows, town.get().id(), WorksBook.pins(level, town.get().id()), "", 0);
    }

    /** Share the collection budget among the marked woodlots. Only the bill can spend real stock. */
    private static java.util.Map<String, Integer> localTimber(ServerLevel level, CommonsTowns.View town) {
        var counts = new java.util.HashMap<String, Integer>();
        var lots = town.districts().all().stream().filter(d ->
                d.kind == com.cybersicilian.exile.rules.district.DistrictKind.WOODLOT && !d.paused()).toList();
        if (lots.isEmpty()) return counts;
        int budget = Math.max(1, 1024 / lots.size());
        for (var lot : lots)
            com.cybersicilian.exile_command.role.work.Felling.timber(level, lot, budget)
                    .forEach((id, units) -> counts.merge(id, units, Integer::sum));
        return counts;
    }

    private static void sendBook(ServerPlayer player, Sessions.Session session, String feedback, int count) {
        var level = player.serverLevel();
        List<PlanCosts.Quote> lines = player.connection.hasChannel(PlanCosts.TYPE) ? new ArrayList<>() : null;
        var page = book(level,session.post(),lines);
        PacketDistributor.sendToPlayer(player, feedback.isEmpty() ? page : page.reply(feedback,count));
        if (lines != null && page.town() && CommonsBuilding.maySetPolicy(player, session, page.townId()))
            PacketDistributor.sendToPlayer(player, new PlanCosts(page.townId(), List.copyOf(lines)));
    }

    static void order(ServerPlayer p, Order msg) {
        Sessions.Session s = Sessions.civic(p);
        if (s == null || p.serverLevel().dimension() != s.dimension()) return;
        ServerLevel level = p.serverLevel();
        if (!PostRules.commons()) return;
        if (msg.id().isEmpty()) {
            sendBook(p, s, "", 0);
            return;
        }
        var town = Stamps.townAt(level, s.post());
        boolean sign = town.isPresent() && CommonsBuilding.mayPlan(p, s, town.get());
        int count = sign ? stamp(p, s, msg, town.get()) : 0;
        if (count == 0) Cue.no(p, s.post(), Why.PLACE);
        sendBook(p, s, !sign ? "rank" : count == 0 ? "blocked" : msg.draft() ? "drafted" : "planned", count);
    }

    /** Keeps a copy of the boxed building when the post can see both corners and the box is the town's. */
    private static void capture(ServerPlayer p, Capture msg) {
        Sessions.Session s = Sessions.civic(p);
        if (s == null || p.serverLevel().dimension() != s.dimension() || !PostRules.commons()) return;
        ServerLevel level = p.serverLevel();
        Optional<CommonsTowns.View> town = Stamps.townAt(level, s.post());
        Lookout look = PostRules.lookout(level, p, s.post(), s.range());
        boolean sign = town.isPresent() && CommonsBuilding.mayPlan(p, s, town.get());
        boolean kept = sign && level.isLoaded(msg.a()) && level.isLoaded(msg.b()) && look.reachesBlock(level, msg.a().below()) && look.reachesBlock(level, msg.b().below())
                && com.cybersicilian.exile_command.role.growth.TownTemplates.get(level)
                        .capture(level, town.get(), msg.a(), msg.b(), Math.min(town.get().act(), 9)).isPresent();
        if (!kept) Cue.no(p, s.post(), Why.PLACE);
        sendBook(p, s, !sign ? "rank" : kept ? "captured" : "uncopied", 0);
    }

    private static int stamp(ServerPlayer p, Sessions.Session s, Order msg, CommonsTowns.View town) {
        ServerLevel level = p.serverLevel();
        ResourceLocation id = ResourceLocation.tryParse(msg.id());
        if (id == null || !level.isLoaded(msg.at())) return 0;
        var template = Stamps.template(level, town, id, msg.timber());
        if (template.isPresent() && template.get().blueprint().tags().contains("local_timber") && msg.timber().isEmpty()) return 0;
        if (template.isEmpty()) return 0;
        Lookout look = PostRules.lookout(level, p, s.post(), s.range());
        return Stamps.street(level, town, template.get(), msg.turns(), new StreetPlan.Lot(msg.at().getX(), msg.at().getZ()),
                new StreetPlan.Lot(msg.end().getX(), msg.end().getZ()), pos -> look.reachesBlock(level, pos), msg.draft());
    }
}
