package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.ExileCommand;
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

    public static final int MAX_ROWS = 12, MAX_NEEDS = 32;

    /** One line of a bill: the item, how many the work still needs, how many the stores hold, and whether craftsfolk can make it. */
    public record Need(String item, int need, int have, boolean makes) {
        static final StreamCodec<ByteBuf, Need> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Need::item,
                ByteBufCodecs.VAR_INT, Need::need, ByteBufCodecs.VAR_INT, Need::have, ByteBufCodecs.BOOL, Need::makes, Need::new);
    }

    /**
     * One work: its blueprint id, the kind it was commissioned as ("" for a stamp or the town's own growth), how far
     * along it is (percent of its steps), and its bill, most lacking first.
     */
    public record Row(String blueprint, String kind, int done, List<Need> needs) {
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Row::blueprint,
                ByteBufCodecs.stringUtf8(32), Row::kind, ByteBufCodecs.VAR_INT, Row::done,
                Need.CODEC.apply(ByteBufCodecs.list(MAX_NEEDS)), Row::needs, Row::new);
    }

    /**
     * Server to client: the town's works. {@code note} is how an outline order went ({@code Commissions.Reply} id, ""
     * for none) with the kind and the trade it was chosen for; {@code town} is false when the post stands in no town.
     */
    public record Works(boolean town, String note, String kind, String trade, int craftsfolk, List<Row> rows) implements CustomPacketPayload {
        public static final Works NONE = new Works(false, "", "", "", 0, List.of());
        public static final Type<Works> TYPE = new Type<>(ExileCommand.id("build_works"));
        public static final StreamCodec<ByteBuf, Works> CODEC = StreamCodec.of((buf, w) -> {
            ByteBufCodecs.BOOL.encode(buf, w.town());
            ByteBufCodecs.stringUtf8(32).encode(buf, w.note());
            ByteBufCodecs.stringUtf8(32).encode(buf, w.kind());
            ByteBufCodecs.stringUtf8(64).encode(buf, w.trade());
            ByteBufCodecs.VAR_INT.encode(buf, w.craftsfolk());
            Row.CODEC.apply(ByteBufCodecs.list(MAX_ROWS)).encode(buf, w.rows());
        }, buf -> new Works(ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.stringUtf8(32).decode(buf), ByteBufCodecs.stringUtf8(32).decode(buf),
                ByteBufCodecs.stringUtf8(64).decode(buf), ByteBufCodecs.VAR_INT.decode(buf), Row.CODEC.apply(ByteBufCodecs.list(MAX_ROWS)).decode(buf)));

        @Override
        public Type<Works> type() { return TYPE; }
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

    static void register(PayloadRegistrar r) {
        r.playToClient(Works.TYPE, Works.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.works(msg)))
                .playToServer(Outline.TYPE, Outline.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) outline(p, msg);
                }));
    }

    private static void outline(ServerPlayer p, Outline msg) {
        Sessions.Session s = Sessions.get(p);
        if (s == null || p.serverLevel().dimension() != s.dimension() || !PostRules.commons()) return;
        ServerLevel level = p.serverLevel();
        Optional<CommonsTowns.View> town = Stamps.townAt(level, s.post());
        if (msg.a().equals(msg.b())) {
            PacketDistributor.sendToPlayer(p, WorksBook.of(level, town, "", "", ""));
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
        PacketDistributor.sendToPlayer(p, WorksBook.of(level, town, out.reply().id(), out.kind(), out.trade()));
    }

    /** Tells the keeper who drew an outline how its plan ended, if they still watch from a post. */
    public static void tell(Commissions.Outcome out) {
        var server = ServerLifecycleHooks.getCurrentServer();
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(out.player());
        Sessions.Session s = p == null ? null : Sessions.get(p);
        if (s == null || p.serverLevel().dimension() != s.dimension()) return;
        ServerLevel level = p.serverLevel();
        PacketDistributor.sendToPlayer(p, WorksBook.of(level, Stamps.townAt(level, s.post()), out.reply().id(), out.kind(), out.trade()));
    }
}
