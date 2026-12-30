package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsSkills;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** A bounded, requested page of the officer's job book. No coordinates or remote entity handles. */
public final class SkillNetwork {
    private SkillNetwork() {}

    public static final int WIDTH = 6, PAGE = 48;
    private static final StreamCodec<ByteBuf, String> ID = ByteBufCodecs.stringUtf8(64);
    private static final StreamCodec<ByteBuf, Integer> N = ByteBufCodecs.VAR_INT;

    public record Query(UUID town, String trade, int group, int sort, int page) {
        static final StreamCodec<ByteBuf, Query> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Query::town,
                ID, Query::trade, N, Query::group, N, Query::sort, N, Query::page, Query::new);
    }

    /** The worker and pin the player saw. Clearing requires the exact same pin as setting one. */
    public record Change(UUID worker, String before, boolean release) {
        static final StreamCodec<ByteBuf, Change> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Change::worker,
                ID, Change::before, ByteBufCodecs.BOOL, Change::release, Change::new);
    }

    public record Request(int serial, Query query, Optional<Change> change) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ExileCommand.id("skill_request"));
        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(N, Request::serial,
                Query.CODEC, Request::query, ByteBufCodecs.optional(Change.CODEC), Request::change, Request::new);
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Cell(long xp, int learning) {
        static final StreamCodec<ByteBuf, Cell> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, Cell::xp,
                N, Cell::learning, Cell::new);
    }

    public record Row(UUID worker, String name, String job, String pin, String held, List<Cell> cells) {
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Row::worker,
                ID, Row::name, ID, Row::job, ID, Row::pin, ID, Row::held,
                Cell.CODEC.apply(ByteBufCodecs.list(WIDTH)), Row::cells, Row::new);
    }

    /** The server returns the actual (clamped) page, even when someone has just left. */
    public record Header(Query query, int groups, int total, boolean mayEdit, boolean changed) {
        static final StreamCodec<ByteBuf, Header> CODEC = StreamCodec.composite(Query.CODEC, Header::query,
                N, Header::groups, N, Header::total, ByteBufCodecs.BOOL, Header::mayEdit,
                ByteBufCodecs.BOOL, Header::changed, Header::new);
    }

    public record Book(int serial, Header header, List<String> skills, List<Row> people) implements CustomPacketPayload {
        public static final Type<Book> TYPE = new Type<>(ExileCommand.id("skill_book"));
        public static final StreamCodec<ByteBuf, Book> CODEC = StreamCodec.composite(N, Book::serial,
                Header.CODEC, Book::header, ID.apply(ByteBufCodecs.list(WIDTH)), Book::skills,
                Row.CODEC.apply(ByteBufCodecs.list(PAGE)), Book::people, Book::new);
        @Override public Type<Book> type() { return TYPE; }

        public static Book unavailable(Request request) {
            return new Book(request.serial(), new Header(request.query(), 0, 0, false, true), List.of(), List.of());
        }
    }

    static void register(PayloadRegistrar r) {
        r.playToClient(Book.TYPE, Book.CODEC, (m, ctx) -> ctx.enqueueWork(() -> ClientBridge.skills(m)));
        r.playToServer(Request.TYPE, Request.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            var session = Sessions.civic(p);
            if (session == null || p.serverLevel().dimension() != session.dimension()) return;
            PacketDistributor.sendToPlayer(p, PostRules.commons() ? CommonsSkills.request(p, session, m) : Book.unavailable(m));
        }));
    }
}
