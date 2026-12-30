package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import java.util.UUID;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.growth.Commissions;
import com.cybersicilian.exile_command.role.growth.Stamps;
import com.cybersicilian.exile_command.role.growth.WorksBook;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Buildings by outline and the town's works (docs/commissions.md): from the post's view a keeper draws an outline and
 * the town commissions a building for it ({@link Commissions}); the town page's Works tab lists every building under
 * way with its bill of materials ({@link WorksBook}). The outline's corners must be in the post's sight, as every
 * order is. The works come back after each order, with a note saying how the order went.
 */
public final class BuildNetwork {
    private BuildNetwork() {}

    public static final int MAX_ROWS = 12, MAX_NEEDS = 128, MAX_BATCHES = 32, MAX_PARTS = 9;
    public enum Feedback { NONE, CHANGED, STALE, DENIED, SURVEY, ERASED, SUPPLIED }
    public enum Phase { PLANNED, GROUND, CLEAR, STRUCTURE, FITTING, LAST, UNLOADED, UNAVAILABLE }

    /** The position is for the camera. Only the current post's town and an exact site and stage may give orders. */
    public record Site(String key, int stage, long revision, BlockPos origin, BuildQueue.Mode mode, Phase phase,
                       int hands, int skipped, int shortBy, int omitted) {
        static final StreamCodec<ByteBuf, Site> CODEC = StreamCodec.of((b, v) -> {
            ByteBufCodecs.stringUtf8(64).encode(b, v.key);
            ByteBufCodecs.VAR_INT.encode(b, v.stage);
            b.writeLong(v.revision);
            BlockPos.STREAM_CODEC.encode(b, v.origin);
            b.writeByte(v.mode.ordinal());
            b.writeByte(v.phase.ordinal());
            for (int n : new int[] {v.hands, v.skipped, v.shortBy, v.omitted}) ByteBufCodecs.VAR_INT.encode(b, n);
        }, b -> new Site(ByteBufCodecs.stringUtf8(64).decode(b), ByteBufCodecs.VAR_INT.decode(b), b.readLong(),
                BlockPos.STREAM_CODEC.decode(b), BuildQueue.Mode.values()[b.readUnsignedByte()], Phase.values()[b.readUnsignedByte()],
                ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b)));
    }

    /** One line of a bill: the item, how many the work still needs, how many the stores hold, and whether craftsfolk can make it. */
    public record Need(String item, int need, int have, boolean makes) {
        static final StreamCodec<ByteBuf, Need> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Need::item,
                ByteBufCodecs.VAR_INT, Need::need, ByteBufCodecs.VAR_INT, Need::have, ByteBufCodecs.BOOL, Need::makes, Need::new);
    }

    /** An example batch is advice. Its changing ingredient stock must never become part of a signed gift. */
    public record Batch(String product, int gives, List<Need> parts) {
        public Batch {
            parts = List.copyOf(parts);
            if (gives <= 0 || parts.isEmpty() || parts.size() > MAX_PARTS)
                throw new IllegalArgumentException("Bad batch size");
        }
        static final StreamCodec<ByteBuf, Batch> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Batch::product,
                ByteBufCodecs.VAR_INT, Batch::gives, Need.CODEC.apply(ByteBufCodecs.list(MAX_PARTS)), Batch::parts, Batch::new);
    }

    /**
     * One work: its blueprint id, the kind it was commissioned as ("" for a stamp or the town's own growth), how far
     * along it is (percent of its steps), and its bill, most lacking first.
     */
    public record Row(String blueprint, String kind, int done, Site site, List<Need> needs) {
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Row::blueprint,
                ByteBufCodecs.stringUtf8(32), Row::kind, ByteBufCodecs.VAR_INT, Row::done, Site.CODEC, Row::site,
                Need.CODEC.apply(ByteBufCodecs.list(MAX_NEEDS)), Row::needs, Row::new);
    }

    /**
     * Server to client: the town's works. {@code note} is how an outline order went ({@code Commissions.Reply} id, ""
     * for none) with the kind and the trade it was chosen for; {@code town} is false when the post stands in no town.
     */
    public record Works(boolean town, String note, String kind, String trade, int craftsfolk, int builders, int helpers,
                        int crew, boolean crewCrafts, boolean mayPlan,
                        UUID townId, int first, int total, int completed, Feedback feedback, List<Row> rows, List<Batch> batches) implements CustomPacketPayload {
        public static final Works NONE = new Works(false, "", "", "", 0, 0, 0, 0, false, false, new UUID(0, 0), 0, 0, 0, Feedback.NONE, List.of(), List.of());
        public Works {
            rows = List.copyOf(rows);
            batches = List.copyOf(batches);
            if (batches.size() > MAX_BATCHES) throw new IllegalArgumentException("Too many batches");
            if (completed < 0 || first < 0 || total < first || rows.size() > MAX_ROWS || rows.size() > total - first)
                throw new IllegalArgumentException("Bad construction page");
        }

        public static final Type<Works> TYPE = new Type<>(ExileCommand.id("build_works"));
        public static final StreamCodec<ByteBuf, Works> CODEC = StreamCodec.of((buf, w) -> {
            buf.writeBoolean(w.town);
            ByteBufCodecs.stringUtf8(32).encode(buf, w.note);
            ByteBufCodecs.stringUtf8(32).encode(buf, w.kind);
            ByteBufCodecs.stringUtf8(64).encode(buf, w.trade);
            ByteBufCodecs.VAR_INT.encode(buf, w.craftsfolk);
            ByteBufCodecs.VAR_INT.encode(buf, w.builders);
            ByteBufCodecs.VAR_INT.encode(buf, w.helpers);
            ByteBufCodecs.VAR_INT.encode(buf, w.crew);
            buf.writeBoolean(w.crewCrafts);
            buf.writeBoolean(w.mayPlan);
            buf.writeLong(w.townId.getMostSignificantBits()).writeLong(w.townId.getLeastSignificantBits());
            ByteBufCodecs.VAR_INT.encode(buf, w.first);
            ByteBufCodecs.VAR_INT.encode(buf, w.total);
            ByteBufCodecs.VAR_INT.encode(buf, w.completed);
            buf.writeByte(w.feedback.ordinal());
            Row.CODEC.apply(ByteBufCodecs.list(MAX_ROWS)).encode(buf, w.rows);
            Batch.CODEC.apply(ByteBufCodecs.list(MAX_BATCHES)).encode(buf, w.batches);
        }, b -> new Works(b.readBoolean(), ByteBufCodecs.stringUtf8(32).decode(b), ByteBufCodecs.stringUtf8(32).decode(b),
                ByteBufCodecs.stringUtf8(64).decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
                ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), b.readBoolean(), b.readBoolean(),
                new UUID(b.readLong(), b.readLong()), ByteBufCodecs.VAR_INT.decode(b),
                ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), Feedback.values()[b.readUnsignedByte()],
                Row.CODEC.apply(ByteBufCodecs.list(MAX_ROWS)).decode(b),
                Batch.CODEC.apply(ByteBufCodecs.list(MAX_BATCHES)).decode(b)));
        @Override public Type<Works> type() { return TYPE; }
    }

    /** Reading a page or a map pin uses change -1. An edit names the last policy revision the player saw. */
    public record Order(UUID townId, String site, int stage, long revision, int change, int first) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(ExileCommand.id("build_policy"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.of((b, o) -> {
            b.writeLong(o.townId.getMostSignificantBits()).writeLong(o.townId.getLeastSignificantBits());
            ByteBufCodecs.stringUtf8(64).encode(b, o.site);
            ByteBufCodecs.VAR_INT.encode(b, o.stage);
            b.writeLong(o.revision);
            b.writeByte(o.change);
            ByteBufCodecs.VAR_INT.encode(b, o.first);
        }, b -> new Order(new UUID(b.readLong(), b.readLong()), ByteBufCodecs.stringUtf8(64).decode(b),
                ByteBufCodecs.VAR_INT.decode(b), b.readLong(), b.readByte(), ByteBufCodecs.VAR_INT.decode(b)));

        public static Order read(Works book, int first) { return new Order(book.townId(), "", 0, 0, -1, first); }

        public static Order inspect(UUID town, String site) { return new Order(town, site, 0, 0, -1, 0); }

        public static Order edit(Works book, Site site, BuildQueue.Change change) {
            return new Order(book.townId(), site.key(), site.stage(), site.revision(), change.ordinal(), book.first());
        }

        @Override public Type<Order> type() { return TYPE; }
    }

    /**
     * Client to server: commission a building on the outline between ground corners {@code a} and {@code b}, its door
     * on the side {@code turns} quarters clockwise of north. Equal corners only ask for the works.
     */
    public record Outline(BlockPos a, BlockPos b, int turns) implements CustomPacketPayload {
        public static final Type<Outline> TYPE = new Type<>(ExileCommand.id("build_outline"));
        public static final StreamCodec<ByteBuf, Outline> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Outline::a,
                BlockPos.STREAM_CODEC, Outline::b, ByteBufCodecs.VAR_INT, Outline::turns, Outline::new);

        public static Outline ask() {
            return new Outline(BlockPos.ZERO, BlockPos.ZERO, 0);
        }

        @Override
        public Type<Outline> type() { return TYPE; }
    }

    /** A reviewed delivery from the player's own inventory. The server recomputes the complete quote. */
    public record Delivery(Order order, Need line, int inventory, int quantity) implements CustomPacketPayload {
        public static final Type<Delivery> TYPE = new Type<>(ExileCommand.id("build_delivery"));
        public static final StreamCodec<ByteBuf, Delivery> CODEC = StreamCodec.composite(Order.CODEC, Delivery::order,
                Need.CODEC, Delivery::line, ByteBufCodecs.VAR_INT, Delivery::inventory, ByteBufCodecs.VAR_INT,
                Delivery::quantity, Delivery::new);
        @Override public Type<Delivery> type() { return TYPE; }
    }

    static void register(PayloadRegistrar r) {
        r.playToServer(Delivery.TYPE, Delivery.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            var session = Sessions.civic(p);
            if (session == null || !PostRules.commons() || msg.order().first() < 0) return;
            var town = Stamps.townAt(p.serverLevel(), session.post());
            var result = Feedback.DENIED;
            if (town.isPresent() && CommonsBuilding.mayPlan(p, session, town.get())) {
                result = com.cybersicilian.exile_command.role.growth.MaterialDelivery.commit(p, town.get(), msg)
                        ? Feedback.SUPPLIED : Feedback.STALE;
            }
            reply(p, session, town, "", "", "", msg.order().first(), result, msg.order().site());
        }));
        r.playToServer(Order.TYPE, Order.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) control(p, msg);
        }));
        r.playToClient(Works.TYPE, Works.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.works(msg)))
                .playToServer(Outline.TYPE, Outline.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) outline(p, msg);
                }));
    }

    static void control(ServerPlayer p, Order msg) {
        Sessions.Session session = Sessions.civic(p);
        if (session == null || !PostRules.commons() || msg.first() < 0) return;
        var town = Stamps.townAt(p.serverLevel(), session.post());
        Feedback result = Feedback.NONE;
        if (msg.change() == -1 && !msg.site().isEmpty()) {
            if (town.isEmpty() || !town.get().id().equals(msg.townId())) return;
        } else if (!msg.site().isEmpty()) {
            if (town.isEmpty() || !CommonsBuilding.mayPlan(p, session, town.get())) result = Feedback.DENIED;
            else {
                var level = p.serverLevel();
                var look = PostRules.lookout(level, p, session.post(), session.range());
                result = WorksBook.apply(level, town.get(), msg, pos -> look.reachesBlock(level, pos));
            }
        }
        reply(p, session, town, "", "", "", msg.first(), result, result == Feedback.ERASED ? "" : msg.site());
    }

    private static void reply(ServerPlayer p, Sessions.Session session, Optional<CommonsTowns.View> town, String note,
                              String kind, String trade, int first, Feedback feedback, String focus) {
        boolean sign = town.isPresent() && CommonsBuilding.mayPlan(p, session, town.get());
        PacketDistributor.sendToPlayer(p, WorksBook.of(p.serverLevel(), town, note, kind, trade, sign, first, feedback, focus));
    }

    private static void outline(ServerPlayer p, Outline msg) {
        Sessions.Session s = Sessions.civic(p);
        if (s == null || p.serverLevel().dimension() != s.dimension() || !PostRules.commons()) return;
        ServerLevel level = p.serverLevel();
        Optional<CommonsTowns.View> town = Stamps.townAt(level, s.post());
        if (msg.a().equals(msg.b())) {
            reply(p, s, town, "", "", "", 0, Feedback.NONE, "");
            return;
        }
        if (town.isPresent() && !CommonsBuilding.mayPlan(p, s, town.get())) {
            reply(p, s, town, "", "", "", 0, Feedback.DENIED, "");
            return;
        }
        Commissions.Outcome out;
        if (town.isEmpty()) {
            out = new Commissions.Outcome(p.getUUID(), Commissions.Reply.NO_TOWN, "", "");
        } else {
            Lookout look = PostRules.lookout(level, p, s.post(), s.range());
            boolean seen = level.isLoaded(msg.a()) && level.isLoaded(msg.b())
                    && look.reachesBlock(level, msg.a().below()) && look.reachesBlock(level, msg.b().below());
            out = seen ? Commissions.order(level, p.getUUID(), town.get(), msg.a(), msg.b(), msg.turns())
                    : new Commissions.Outcome(p.getUUID(), Commissions.Reply.NO_GROUND, "", "");
        }
        if (out.reply() != Commissions.Reply.PLANNING && out.reply() != Commissions.Reply.RAISED) Cue.no(p, msg.a(), Why.PLACE);
        reply(p, s, town, out.reply().id(), out.kind(), out.trade(), 0, Feedback.NONE, "");
    }

    /** Tells the keeper who drew an outline how its plan ended, if they still watch from a post. */
    public static void tell(Commissions.Outcome out) {
        var server = ServerLifecycleHooks.getCurrentServer();
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(out.player());
        Sessions.Session s = p == null ? null : Sessions.civic(p);
        if (s == null || p.serverLevel().dimension() != s.dimension()) return;
        ServerLevel level = p.serverLevel();
        reply(p, s, Stamps.townAt(level, s.post()), out.reply().id(), out.kind(), out.trade(), 0, Feedback.NONE, "");
    }
}
