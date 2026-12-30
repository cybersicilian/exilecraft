package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_legends.ExileLegends;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only display text and a cursor cross the wire. Targets, prices, reserve levels and permissions stay on the server. */
public final class CouncilNetwork {
    public static final int WINDOW = 96;
    public enum Tab { TOWNS, ROADS, TITLES, COURT, OFFICES }
    public enum Request { BROWSE, COMMIT, REFRESH, CLOSE }

    private CouncilNetwork() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, path);
    }

    private static String clip(String s, int limit) {
        if (s.length() <= limit) return s;
        int end = limit - 1;
        if (Character.isHighSurrogate(s.charAt(end - 1))) end--;
        return s.substring(0, end) + "…";
    }

    public record Line(String title, String figure, String detail, String verb) {
        public Line {
            title = clip(title, 160);
            figure = clip(figure, 64);
            detail = clip(detail, 768);
            verb = clip(verb, 48);
        }
        static final StreamCodec<ByteBuf, Line> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(160), Line::title, ByteBufCodecs.stringUtf8(64), Line::figure,
                ByteBufCodecs.stringUtf8(768), Line::detail, ByteBufCodecs.stringUtf8(48), Line::verb, Line::new);
    }

    public record Book(long token, long previous, String banner, String notice, int tab, int first, int count, int focus,
                       List<Line> lines) implements CustomPacketPayload {
        public Book {
            banner = clip(banner, 180);
            notice = clip(notice, 240);
            lines = List.copyOf(lines);
            if (tab < 0 || tab >= Tab.values().length || first < 0 || count < 1 || lines.isEmpty()
                    || lines.size() > WINDOW || first > count - lines.size() || focus < first || focus - first >= lines.size())
                throw new IllegalArgumentException("Council page outside its section");
        }
        /** A session id comes from the low word of a UUID and cannot be zero. Reply inside this folio only. */
        static Book closed(long previous, int tab) {
            return new Book(0, previous, "Council Closed", "", tab, 0, 1, 0,
                    List.of(new Line("Session Ended", "", "Return to the Survey Desk or reopen the letter.", "")));
        }

        public static final Type<Book> TYPE = new Type<>(id("council_book"));
        public static final StreamCodec<ByteBuf, Book> CODEC = StreamCodec.of((b, v) -> {
            b.writeLong(v.token);
            b.writeLong(v.previous);
            ByteBufCodecs.stringUtf8(180).encode(b, v.banner);
            ByteBufCodecs.stringUtf8(240).encode(b, v.notice);
            b.writeByte(v.tab);
            ByteBufCodecs.VAR_INT.encode(b, v.first);
            ByteBufCodecs.VAR_INT.encode(b, v.count);
            ByteBufCodecs.VAR_INT.encode(b, v.focus);
            Line.CODEC.apply(ByteBufCodecs.list(WINDOW)).encode(b, v.lines);
        }, b -> new Book(b.readLong(), b.readLong(), ByteBufCodecs.stringUtf8(180).decode(b), ByteBufCodecs.stringUtf8(240).decode(b),
                b.readByte(), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
                ByteBufCodecs.VAR_INT.decode(b), Line.CODEC.apply(ByteBufCodecs.list(WINDOW)).decode(b)));

        @Override public Type<Book> type() { return TYPE; }
    }

    public record Turn(long token, int request, int tab, int index) implements CustomPacketPayload {
        public static final Type<Turn> TYPE = new Type<>(id("council_turn"));
        public static final StreamCodec<ByteBuf, Turn> CODEC = StreamCodec.of((b, v) -> {
            b.writeLong(v.token);
            b.writeByte(v.request);
            b.writeByte(v.tab);
            ByteBufCodecs.VAR_INT.encode(b, v.index);
        }, b -> new Turn(b.readLong(), b.readByte(), b.readByte(), ByteBufCodecs.VAR_INT.decode(b)));
        @Override public Type<Turn> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(Book.TYPE, Book.CODEC, (msg, ctx) -> ctx.enqueueWork(() ->
                com.cybersicilian.exile_legends.realm.client.CouncilScreen.show(msg)))
                .playToServer(Turn.TYPE, Turn.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) CouncilDesk.turn(p, msg);
                }));
    }
}
