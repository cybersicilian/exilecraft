package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.post.Zoning;
import com.cybersicilian.exile_core.cue.Cue;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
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

    /** One district as the view draws it and the roster lists it. */
    public record View(int id, String kind, String name, int width, long[] cells) {
        static final StreamCodec<ByteBuf, View> CODEC = StreamCodec.of((buf, v) -> {
            ByteBufCodecs.VAR_INT.encode(buf, v.id);
            ByteBufCodecs.STRING_UTF8.encode(buf, v.kind);
            ByteBufCodecs.STRING_UTF8.encode(buf, v.name);
            ByteBufCodecs.VAR_INT.encode(buf, v.width);
            ByteBufCodecs.VAR_INT.encode(buf, v.cells.length);
            for (long l : v.cells) buf.writeLong(l);
        }, buf -> {
            int id = ByteBufCodecs.VAR_INT.decode(buf);
            String kind = ByteBufCodecs.STRING_UTF8.decode(buf), name = ByteBufCodecs.STRING_UTF8.decode(buf);
            int width = ByteBufCodecs.VAR_INT.decode(buf);
            long[] cells = new long[Math.min(ByteBufCodecs.VAR_INT.decode(buf), 1 << 16)];
            for (int i = 0; i < cells.length; i++) cells[i] = buf.readLong();
            return new View(id, kind, name, width, cells);
        });
    }

    public record Book(List<View> districts) implements CustomPacketPayload {
        public static final Type<Book> TYPE = new Type<>(ExileCommand.id("districts"));
        public static final StreamCodec<ByteBuf, Book> CODEC = View.CODEC.apply(ByteBufCodecs.list(MAX_DISTRICTS))
                .map(Book::new, Book::districts);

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
                }));
    }

    /** The post's town's districts, as the view takes them. */
    public static Book list(ServerLevel level, BlockPos post) {
        List<View> out = new ArrayList<>();
        for (Districts.District d : Zoning.view(level, post)) {
            if (out.size() >= MAX_DISTRICTS) break;
            out.add(new View(d.id, d.kind.id(), d.name(), d.width(), d.cells.pack()));
        }
        return new Book(out);
    }

    private static void paint(ServerPlayer p, Paint msg) {
        Sessions.Session s = Sessions.get(p);
        if (s == null) return;
        DistrictKind kind = DistrictKind.of(msg.kind()).orElse(null);
        if (kind == null || Zoning.paint(p, s, kind, msg.from(), msg.to(), msg.erase()) == 0) {
            Cue.no(p, msg.to());
            return;
        }
        PacketDistributor.sendToPlayer(p, list(p.serverLevel(), s.post()));
    }

    private static void road(ServerPlayer p, Road msg) {
        Sessions.Session s = Sessions.get(p);
        if (s == null) return;
        if (Zoning.road(p, s, msg.points(), msg.width()) == 0) {
            Cue.no(p, msg.points().isEmpty() ? p.blockPosition() : msg.points().getLast());
            return;
        }
        PacketDistributor.sendToPlayer(p, list(p.serverLevel(), s.post()));
    }

    private static void rename(ServerPlayer p, Rename msg) {
        Sessions.Session s = Sessions.get(p);
        if (s == null) return;
        if (!Zoning.rename(p, s, msg.id(), msg.name())) Cue.no(p);
        else PacketDistributor.sendToPlayer(p, list(p.serverLevel(), s.post()));
    }
}
