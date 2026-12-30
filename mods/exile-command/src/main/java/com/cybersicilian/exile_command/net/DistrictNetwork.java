package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Zoning;
import com.cybersicilian.exile_command.role.work.DistrictStatus;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The district tray's packets (docs/plans/districts.md § 4, #2442): paint, draw a road and rename go to the server;
 * the town's districts come back to the view after each change and with the town line every two seconds.
 */
public final class DistrictNetwork {
    private DistrictNetwork() {}

    /** The most districts sent to a view. */
    static final int MAX_DISTRICTS = 256;

    /**
     * One district as the view draws it and the roster lists it, with its live row (#2463): hands today, the tool on
     * its ground (item id, "" for none) and the durability it has left (0-100), today's units, and its lacks
     * ({@link DistrictStatus}).
     */
    public record View(int id, String kind, String name, int width, long[] cells, String peg, int priority, DistrictStatus.Status status) {
        static final StreamCodec<ByteBuf, View> CODEC = StreamCodec.of((buf, v) -> {
            ByteBufCodecs.VAR_INT.encode(buf, v.id);
            ByteBufCodecs.STRING_UTF8.encode(buf, v.kind);
            ByteBufCodecs.STRING_UTF8.encode(buf, v.name);
            ByteBufCodecs.VAR_INT.encode(buf, v.width);
            ByteBufCodecs.VAR_INT.encode(buf, v.cells.length);
            for (long l : v.cells) buf.writeLong(l);
            ByteBufCodecs.STRING_UTF8.encode(buf, v.peg);
            buf.writeByte(v.priority);
            DistrictStatus.Status s = v.status;
            ByteBufCodecs.VAR_INT.encode(buf, s.workers());
            ByteBufCodecs.STRING_UTF8.encode(buf, s.tool());
            ByteBufCodecs.VAR_INT.encode(buf, s.wear());
            ByteBufCodecs.VAR_LONG.encode(buf, s.yield());
            ByteBufCodecs.VAR_INT.encode(buf, s.lacks().size());
            for (String l : s.lacks()) ByteBufCodecs.STRING_UTF8.encode(buf, l);
        }, buf -> {
            int id = ByteBufCodecs.VAR_INT.decode(buf);
            String kind = ByteBufCodecs.STRING_UTF8.decode(buf), name = ByteBufCodecs.STRING_UTF8.decode(buf);
            int width = ByteBufCodecs.VAR_INT.decode(buf);
            long[] cells = new long[Math.min(ByteBufCodecs.VAR_INT.decode(buf), 1 << 16)];
            for (int i = 0; i < cells.length; i++) cells[i] = buf.readLong();
            String peg = ByteBufCodecs.STRING_UTF8.decode(buf);
            int priority = buf.readByte();
            int workers = ByteBufCodecs.VAR_INT.decode(buf);
            String tool = ByteBufCodecs.STRING_UTF8.decode(buf);
            int wear = ByteBufCodecs.VAR_INT.decode(buf);
            long yield = ByteBufCodecs.VAR_LONG.decode(buf);
            List<String> lacks = new ArrayList<>();
            for (int i = Math.min(ByteBufCodecs.VAR_INT.decode(buf), 16); i > 0; i--) lacks.add(ByteBufCodecs.STRING_UTF8.decode(buf));
            return new View(id, kind, name, width, cells, peg, priority, new DistrictStatus.Status(workers, tool, wear, yield, List.copyOf(lacks)));
        });
    }

    public record Book(UUID town, List<View> districts) implements CustomPacketPayload {
        public static final Type<Book> TYPE = new Type<>(ExileCommand.id("districts"));
        public static final StreamCodec<ByteBuf, Book> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC,
                Book::town, View.CODEC.apply(ByteBufCodecs.list(MAX_DISTRICTS)), Book::districts, Book::new);

        @Override
        public Type<Book> type() { return TYPE; }
    }

    public record Paint(String kind, BlockPos from, BlockPos to, boolean erase) implements CustomPacketPayload {
        public static final Type<Paint> TYPE = new Type<>(ExileCommand.id("district_paint"));
        public static final StreamCodec<ByteBuf, Paint> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Paint::kind,
                BlockPos.STREAM_CODEC, Paint::from, BlockPos.STREAM_CODEC, Paint::to, ByteBufCodecs.BOOL, Paint::erase, Paint::new);

        @Override
        public Type<Paint> type() { return TYPE; }
    }

    public record Road(List<BlockPos> points, int width) implements CustomPacketPayload {
        public static final Type<Road> TYPE = new Type<>(ExileCommand.id("district_road"));
        public static final StreamCodec<ByteBuf, Road> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(64)), Road::points, ByteBufCodecs.VAR_INT, Road::width, Road::new);

        @Override
        public Type<Road> type() { return TYPE; }
    }

    public record Rename(int id, String name) implements CustomPacketPayload {
        public static final Type<Rename> TYPE = new Type<>(ExileCommand.id("district_rename"));
        public static final StreamCodec<ByteBuf, Rename> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Rename::id,
                ByteBufCodecs.stringUtf8(32), Rename::name, Rename::new);

        @Override
        public Type<Rename> type() { return TYPE; }
    }

    /** A district row's peg set from the roster's Districts tab (#2466). */
    public record Peg(int id, String value) implements CustomPacketPayload {
        public static final Type<Peg> TYPE = new Type<>(ExileCommand.id("district_peg"));
        public static final StreamCodec<ByteBuf, Peg> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Peg::id,
                ByteBufCodecs.stringUtf8(64), Peg::value, Peg::new);

        @Override
        public Type<Peg> type() { return TYPE; }
    }

    public record Priority(UUID town, int id, int before, int after) implements CustomPacketPayload {
        public static final Type<Priority> TYPE = new Type<>(ExileCommand.id("district_priority"));
        public static final StreamCodec<ByteBuf, Priority> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Priority::town, ByteBufCodecs.VAR_INT, Priority::id,
                ByteBufCodecs.VAR_INT, Priority::before, ByteBufCodecs.VAR_INT, Priority::after, Priority::new);
        @Override public Type<Priority> type() { return TYPE; }
    }

    static void register(PayloadRegistrar r) {
        r.playToClient(Book.TYPE, Book.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.districts(msg)))
                .playToServer(Paint.TYPE, Paint.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) paint(p, msg);
                }))
                .playToServer(Road.TYPE, Road.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) road(p, msg);
                }))
                .playToServer(Rename.TYPE, Rename.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) rename(p, msg);
                }))
                .playToServer(Priority.TYPE, Priority.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) priority(p, msg);
                }))
                .playToServer(Peg.TYPE, Peg.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) peg(p, msg);
                }));
    }

    /** The post's town's districts, as the view takes them. */
    public static Book list(ServerLevel level, BlockPos post) {
        List<View> out = new ArrayList<>();
        var town = PostRules.commons() ? CommonsDistricts.of(level, post).orElse(null) : null;
        BlockPos hall = town == null ? null : town.hall();
        for (Districts.District d : Zoning.view(level, post)) {
            if (out.size() >= MAX_DISTRICTS) break;
            DistrictStatus.Status s = hall == null ? DistrictStatus.Status.NONE : DistrictStatus.of(level, hall, d);
            out.add(new View(d.id, d.kind.id(), d.name(), d.width(), d.cells.pack(), d.peg(),
                    town != null && d.productive() ? d.priority().number : -1, s));
        }
        return new Book(town == null ? new UUID(0, 0) : town.town(), out);
    }

    static void paint(ServerPlayer p, Paint msg) {
        Sessions.Session s = Sessions.civic(p);
        if (!PostRules.civic(p, s)) return;
        DistrictKind kind = DistrictKind.of(msg.kind()).orElse(null);
        if (kind == null || Zoning.paint(p, s, kind, msg.from(), msg.to(), msg.erase()) == 0) {
            Cue.no(p, msg.to(), Why.PLACE);
            return;
        }
        PacketDistributor.sendToPlayer(p, list(p.serverLevel(), s.post()));
    }

    private static void road(ServerPlayer p, Road msg) {
        Sessions.Session s = Sessions.civic(p);
        if (!PostRules.civic(p, s)) return;
        if (Zoning.road(p, s, msg.points(), msg.width()) == 0) {
            Cue.no(p, msg.points().isEmpty() ? p.blockPosition() : msg.points().getLast(), Why.PLACE);
            return;
        }
        PacketDistributor.sendToPlayer(p, list(p.serverLevel(), s.post()));
    }

    static void priority(ServerPlayer p, Priority msg) {
        var session = Sessions.civic(p);
        if (!PostRules.civic(p, session) || !PostRules.commons() || p.serverLevel().dimension() != session.dimension()) return;
        var level = p.serverLevel();
        boolean changed = WorkPriority.valid(msg.before()) && WorkPriority.valid(msg.after())
                && CommonsBuilding.maySetPolicy(p, session, msg.town())
                && CommonsDistricts.of(level, session.post()).filter(t -> t.town().equals(msg.town()))
                .map(t -> t.districts().priority(msg.id(), WorkPriority.fromNumber(msg.before()),
                        WorkPriority.fromNumber(msg.after()))).orElse(false);
        if (changed) CommonsDistricts.changed(level);
        else Cue.no(p, Why.CHOOSE);
        PacketDistributor.sendToPlayer(p, list(level, session.post()));
    }

    private static void peg(ServerPlayer p, Peg msg) {
        Sessions.Session s = Sessions.civic(p);
        if (!PostRules.civic(p, s)) return;
        if (!Zoning.peg(p, s, msg.id(), msg.value())) Cue.no(p, Why.CHOOSE);
        else PacketDistributor.sendToPlayer(p, list(p.serverLevel(), s.post()));
    }

    private static void rename(ServerPlayer p, Rename msg) {
        Sessions.Session s = Sessions.civic(p);
        if (!PostRules.civic(p, s)) return;
        if (!Zoning.rename(p, s, msg.id(), msg.name())) Cue.no(p, Why.CHOOSE);
        else PacketDistributor.sendToPlayer(p, list(p.serverLevel(), s.post()));
    }
}
