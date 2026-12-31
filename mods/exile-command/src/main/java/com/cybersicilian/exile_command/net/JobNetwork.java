package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsJobs;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile.rules.work.job.JobBook;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The town page's Jobs tab (docs/townsfolk-jobs.md): the view asks for its town's job sheets, and sets the town's job
 * book (Commons' {@code Settlement.jobs}): the posts a trade is kept at, a trade closed or opened, a task stopped or
 * started, people pinned to a trade. The sheets come back after each order. Without Commons there are no trades.
 */
public final class JobNetwork {
    private JobNetwork() {}

    /** The most trades, tasks a trade, goods a task and people an order sent. */
    public static final int MAX_ROWS = 64, MAX_TASKS = 8, MAX_GOODS = 4, MAX_UNITS = 64;

    /** One task of a trade's sheet: its work goal id, an item that stands for it ("" for none), whether the town stopped it, and the goods it gives. */
    public record Task(String id, String icon, boolean off, List<String> yields) {
        static final StreamCodec<ByteBuf, Task> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(64), Task::id,
                ByteBufCodecs.stringUtf8(128), Task::icon, ByteBufCodecs.BOOL, Task::off,
                ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(MAX_GOODS)), Task::yields, Task::new);
    }

    /**
     * One trade as the Jobs tab lists it: its id, an item that stands for it, how many work it, the posts the town
     * keeps at it, how many of its people are pinned, whether it is closed, whether the town keeps it by itself (a
     * duty: the watch, the lamps), what it lacks ("" for nothing, else {@code no_room:<room>} or
     * {@code no_district:<kind>}) and its tasks.
     */
    public record Row(String trade, String icon, int people, int posts, int pinned, boolean closed, boolean duty, String lack,
                      List<Task> tasks) {
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.of((buf, r) -> {
            ByteBufCodecs.stringUtf8(64).encode(buf, r.trade);
            ByteBufCodecs.stringUtf8(128).encode(buf, r.icon);
            ByteBufCodecs.VAR_INT.encode(buf, r.people);
            ByteBufCodecs.VAR_INT.encode(buf, r.posts);
            ByteBufCodecs.VAR_INT.encode(buf, r.pinned);
            ByteBufCodecs.BOOL.encode(buf, r.closed);
            ByteBufCodecs.BOOL.encode(buf, r.duty);
            ByteBufCodecs.stringUtf8(64).encode(buf, r.lack);
            Task.CODEC.apply(ByteBufCodecs.list(MAX_TASKS)).encode(buf, r.tasks);
        }, buf -> new Row(ByteBufCodecs.stringUtf8(64).decode(buf), ByteBufCodecs.stringUtf8(128).decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.stringUtf8(64).decode(buf),
                Task.CODEC.apply(ByteBufCodecs.list(MAX_TASKS)).decode(buf)));
    }

    /** Server to client: the post's town's job sheets and how many of its people have no trade (-1: the post stands in no town). */
    public record Book(UUID town, int jobless, List<Row> rows, boolean mayEdit, boolean changed, int pinVersion) implements CustomPacketPayload {
        public static final Book NONE = new Book(new UUID(0, 0), -1, List.of(), false, false, 0);
        public static final Type<Book> TYPE = new Type<>(ExileCommand.id("job_book"));
        public static final StreamCodec<ByteBuf, Book> CODEC = StreamCodec.of((buf, b) -> {
            UUIDUtil.STREAM_CODEC.encode(buf, b.town);
            ByteBufCodecs.VAR_INT.encode(buf, b.jobless + 1);
            Row.CODEC.apply(ByteBufCodecs.list(MAX_ROWS)).encode(buf, b.rows);
            buf.writeBoolean(b.mayEdit);
            buf.writeBoolean(b.changed);
            ByteBufCodecs.VAR_INT.encode(buf, b.pinVersion);
        }, buf -> new Book(UUIDUtil.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf) - 1,
                Row.CODEC.apply(ByteBufCodecs.list(MAX_ROWS)).decode(buf), buf.readBoolean(), buf.readBoolean(),
                ByteBufCodecs.VAR_INT.decode(buf)));

        @Override
        public Type<Book> type() { return TYPE; }
    }

    /** What an {@link Order} does. */
    public enum Act {
        /** Only asks for the book. */
        ASK,
        /** Keeps {@code value} people at the trade {@code id}. */
        POSTS,
        /** Closes ({@code value} 1) or opens (0) the trade {@code id}. */
        CLOSE,
        /** Stops ({@code value} 1) or starts (0) the task {@code id}. */
        TASK,
        /** Pins {@code units} (entity ids) to the trade {@code id}; an empty id lets them go back to the market. */
        PIN;

        static final StreamCodec<ByteBuf, Act> CODEC = ByteBufCodecs.idMapper(i ->
                i >= 0 && i < values().length ? values()[i] : ASK, Act::ordinal);
    }

    /** Client to server: one change to the town's job book. */
    public record Order(Act act, String id, int value, List<Integer> units, UUID town, int before) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(ExileCommand.id("job_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(Act.CODEC, Order::act,
                ByteBufCodecs.stringUtf8(64), Order::id, ByteBufCodecs.VAR_INT, Order::value,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX_UNITS)), Order::units,
                UUIDUtil.STREAM_CODEC, Order::town, ByteBufCodecs.VAR_INT, Order::before, Order::new);

        public static Order ask() {
            return new Order(Act.ASK, "", 0, List.of(), Book.NONE.town(), 0);
        }

        /** Closing clears posts. On a close, compare the count being surrendered. On a reopen the trade must still be closed. */
        public static Order toggle(UUID town, Row row) {
            return new Order(Act.CLOSE, row.trade(), row.closed() ? 0 : 1, List.of(), town, row.closed() ? 1 : row.posts());
        }

        /** Compare the field the player saw. A later reply must not revert another commander's order. */
        public boolean current(UUID land, JobBook jobs) {
            if (!town.equals(land)) return false;
            return switch (act) {
                case POSTS -> !jobs.closed(id) && before == jobs.posts(id) && value >= 0 && value <= JobBook.MAX_POSTS;
                case CLOSE -> value == 1 ? !jobs.closed(id) && before == jobs.posts(id)
                        : value == 0 && jobs.closed(id) && before == 1;
                case TASK -> before == (jobs.off(id) ? 1 : 0) && value == 1 - before;
                case PIN -> !units.isEmpty() && before == jobs.pinVersion();
                case ASK -> false;
            };
        }

        @Override
        public Type<Order> type() { return TYPE; }
    }

    static void register(PayloadRegistrar r) {
        r.playToClient(Book.TYPE, Book.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.jobs(msg)))
                .playToServer(Order.TYPE, Order.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) order(p, msg);
                }));
    }

    /** The post's town's job sheets, or {@link Book#NONE} without Commons or a town round the post. */
    public static Book book(ServerLevel level, BlockPos post) {
        if (!ModList.get().isLoaded("exile_commons")) return Book.NONE;
        return CommonsJobs.book(level, post).orElse(Book.NONE);
    }

    static void order(ServerPlayer p, Order msg) {
        Sessions.Session s = Sessions.civic(p);
        if (s == null || p.serverLevel().dimension() != s.dimension()) return;
        ServerLevel level = p.serverLevel();
        boolean allowed = ModList.get().isLoaded("exile_commons")
                && CommonsBuilding.maySetPolicy(p, s, msg.act() == Act.ASK ? null : msg.town());
        boolean changed = msg.act() != Act.ASK && (!allowed || !CommonsJobs.apply(level, s.post(), msg));
        if (changed) Cue.no(p, allowed ? Why.CHOOSE : Why.OWNED);
        var latest = book(level, s.post());
        if (latest.jobless() >= 0 && p.connection.hasChannel(WorkDirectory.Catalog.TYPE))
            PacketDistributor.sendToPlayer(p, CommonsJobs.catalog(latest, level, s.post(), allowed));
        PacketDistributor.sendToPlayer(p, new Book(latest.town(), latest.jobless(), latest.rows(), allowed, changed, latest.pinVersion()));
    }
}
