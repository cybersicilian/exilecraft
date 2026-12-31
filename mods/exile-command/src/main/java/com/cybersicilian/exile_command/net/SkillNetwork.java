package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsSkills;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.Task;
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

    public record Query(UUID town, String trade, int group, int sort, int page, String work) {
        public Query(UUID town, String trade, int group, int sort, int page) {
            this(town, trade, group, sort, page, "");
        }
        static final StreamCodec<ByteBuf, Query> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Query::town,
                ID, Query::trade, N, Query::group, N, Query::sort, N, Query::page, ID, Query::work, Query::new);
    }

    /** The worker and pin the player saw. Clearing requires the exact same pin as setting one. */
    public record Change(UUID worker, String before, boolean release) {
        static final StreamCodec<ByteBuf, Change> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Change::worker,
                ID, Change::before, ByteBufCodecs.BOOL, Change::release, Change::new);
    }

    public record Order(UUID worker, String work, int before, int after) {
        static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Order::worker,
                ID, Order::work, N, Order::before, N, Order::after, Order::new);
    }

    public record Request(int serial, Query query, Optional<Change> change, Optional<Order> order)
            implements CustomPacketPayload {
        public Request(int serial, Query query, Optional<Change> change) {
            this(serial, query, change, Optional.empty());
        }

        public static final Type<Request> TYPE = new Type<>(ExileCommand.id("skill_request"));
        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(N, Request::serial,
                Query.CODEC, Request::query, ByteBufCodecs.optional(Change.CODEC), Request::change,
                ByteBufCodecs.optional(Order.CODEC), Request::order, Request::new);
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Cell(long xp, int learning) {
        static final StreamCodec<ByteBuf, Cell> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, Cell::xp,
                N, Cell::learning, Cell::new);
    }

    public record Needs(int food, int home, int work, int safety, int community, int mood) {
        static final StreamCodec<ByteBuf, Needs> CODEC = StreamCodec.composite(N, Needs::food, N, Needs::home,
                N, Needs::work, N, Needs::safety, N, Needs::community, N, Needs::mood, Needs::new);
    }

    /** The Census Board's public line, a visible warning and context for the last visit. No private talks. */
    public record Outlook(String message, String detail, boolean warning, String tie, String lesson) {
        private static final StreamCodec<ByteBuf, String> LINE = ByteBufCodecs.stringUtf8(96);
        static final StreamCodec<ByteBuf, Outlook> CODEC = StreamCodec.composite(LINE, Outlook::message,
                LINE, Outlook::detail, ByteBufCodecs.BOOL, Outlook::warning, ID, Outlook::tie, ID, Outlook::lesson, Outlook::new);
    }

    public record Profile(String nature, String friend, int effort, String tradeSkill, List<Cell> work, Outlook outlook) {
        static final StreamCodec<ByteBuf, Profile> CODEC = StreamCodec.composite(ID, Profile::nature,
                ID, Profile::friend, N, Profile::effort, ID, Profile::tradeSkill,
                Cell.CODEC.apply(ByteBufCodecs.list(7)), Profile::work, Outlook.CODEC, Profile::outlook, Profile::new);
    }

    public record State(String held, int plan, String duty, Task task, Needs needs, Profile profile) {
        static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(ID, State::held, N, State::plan,
                ID, State::duty, Task.STREAM_CODEC, State::task, Needs.CODEC, State::needs,
                Profile.CODEC, State::profile, State::new);
    }

    public record Row(UUID worker, String name, String job, String pin, State state, List<Cell> cells) {
        public String held() { return state.held(); }

        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Row::worker,
                ID, Row::name, ID, Row::job, ID, Row::pin, State.CODEC, Row::state,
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
            if (ctx.player() instanceof ServerPlayer p) answer(p, m, WorkDirectory.Filter.ALL);
        }));
        WorkDirectory.register(r);
    }

    static void answer(ServerPlayer p, Request request, WorkDirectory.Filter filter) {
        var session = Sessions.civic(p);
        if (session == null || p.serverLevel().dimension() != session.dimension()) return;
        PacketDistributor.sendToPlayer(p, PostRules.commons()
                ? CommonsSkills.request(p, session, request, filter) : Book.unavailable(request));
    }
}
