package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsCamp;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.Task;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** The Charter and Command Post share the same founding roster and the same server-side authorisation. */
public final class CampNetwork {
    private static final UUID NONE = new UUID(0, 0);
    private static final StreamCodec<ByteBuf, String> ID = ByteBufCodecs.stringUtf8(128);
    private static final StreamCodec<ByteBuf, Integer> N = ByteBufCodecs.VAR_INT;
    private static final StreamCodec<ByteBuf, Boolean> FLAG = ByteBufCodecs.BOOL;

    private CampNetwork() {}

    public enum Act { ASK, INVITE, START, REST, DIRECT, AUTO, PIONEER, OPEN, CLOSE, SCOUT, STAY }
    public enum Result { VIEW, SIGNED, CHANGED, STALE, DENIED }

    /** A player confirms the exact cot, meal and first job. The server determines the quantity and selects the stack. */
    public record Offer(int left, int beds, long bed, String food, boolean space, boolean builder) {
        static final Offer EMPTY = new Offer(0, 0, 0, "", false, false);
        public boolean ready() { return left > 0 && beds > 0 && space && !food.isEmpty(); }
        static final StreamCodec<ByteBuf, Offer> CODEC = StreamCodec.composite(N, Offer::left, N, Offer::beds,
                ByteBufCodecs.VAR_LONG, Offer::bed, ID, Offer::food, FLAG, Offer::space, FLAG, Offer::builder, Offer::new);
    }

    public enum Source { READY, NO_SPACE, NO_TARGET, PAUSED, SEARCH }

    public record Lack(String item, int count, boolean timber) {
        public Lack {
            if (count < 1) throw new IllegalArgumentException("Empty claim");
        }
        static final StreamCodec<ByteBuf, Lack> CODEC = StreamCodec.composite(ID, Lack::item, N, Lack::count, FLAG, Lack::timber, Lack::new);
    }

    public record Stock(int areas, boolean tool, boolean allowed, long have, long missing, Source source) {
        static final Stock EMPTY = new Stock(0, false, false, 0, 0, Source.NO_SPACE);
        static final StreamCodec<ByteBuf, Stock> CODEC = StreamCodec.composite(N, Stock::areas, FLAG, Stock::tool, FLAG,
                Stock::allowed, ByteBufCodecs.VAR_LONG, Stock::have, ByteBufCodecs.VAR_LONG, Stock::missing,
                ByteBufCodecs.idMapper(i -> Source.values()[i], Source::ordinal), Stock::source, Stock::new);
    }

    /** Entity ids are sent only in sight. A roster row remains useful without a marker. */
    public record Resident(int entity, String name, String trade, String duty, Task task, boolean housed) {
        static final StreamCodec<ByteBuf, Resident> CODEC = StreamCodec.composite(N, Resident::entity, ID, Resident::name,
                ID, Resident::trade, ID, Resident::duty, Task.STREAM_CODEC, Resident::task, FLAG, Resident::housed, Resident::new);
    }

    public record State(boolean active, boolean directed, int builders, int posts, int rooms, boolean survey) {
        static final State EMPTY = new State(false, false, 0, 0, 0, false);
        static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(FLAG, State::active, FLAG, State::directed,
                N, State::builders, N, State::posts, N, State::rooms, FLAG, State::survey, State::new);
    }

    /** Never export an unseen location, even when the number of usable yards is known. */
    public record Yard(int usable, boolean marked, boolean canAdd, boolean visible, long at, boolean planned) {
        static final Yard NONE = new Yard(0, false, false, false, 0, false);
        public Yard {
            if (!visible) at = 0L;
        }
        static final StreamCodec<ByteBuf, Yard> CODEC = StreamCodec.composite(N, Yard::usable, FLAG, Yard::marked,
                FLAG, Yard::canAdd, FLAG, Yard::visible, ByteBufCodecs.VAR_LONG, Yard::at, FLAG, Yard::planned, Yard::new);
    }

    public record Watch(int guards, int target, int reserved) {
        static final Watch NONE = new Watch(0, 0, 0);
        static final StreamCodec<ByteBuf, Watch> CODEC = StreamCodec.composite(
                N, Watch::guards, N, Watch::target, N, Watch::reserved, Watch::new);
    }

    /** First missing input or next camp operation, observed on the server. */
    public enum Next {
        READY, EDGE, HAMMER, TWIGS, FIBRE, GRAIN, KNIFE, PICK, AXE, KAMA, BAKE;
        private static final StreamCodec<ByteBuf, Next> CODEC = N.map(i -> {
            if (i < 0 || i >= values().length) throw new IllegalArgumentException("Invalid camp operation");
            return values()[i];
        }, Next::ordinal);
    }

    public record Settlement(boolean empty, boolean pioneer, boolean recruiting, boolean scouting, int residents, int food, Next next) {
        static final Settlement NONE = new Settlement(false, false, false, false, 0, 0, Next.READY);
        public Settlement {
            if (residents < 0 || residents > 4 || food < 0 || food > 8)
                throw new IllegalArgumentException("Invalid founding count");
        }
        private record Orders(boolean recruiting, boolean scouting) {
            static final StreamCodec<ByteBuf, Orders> CODEC = StreamCodec.composite(FLAG, Orders::recruiting,
                    FLAG, Orders::scouting, Orders::new);
        }
        static final StreamCodec<ByteBuf, Settlement> CODEC = StreamCodec.composite(FLAG, Settlement::empty,
                FLAG, Settlement::pioneer, Orders.CODEC, s -> new Orders(s.recruiting, s.scouting),
                N, Settlement::residents, N, Settlement::food, Next.CODEC, Settlement::next,
                (empty, pioneer, orders, residents, food, next) -> new Settlement(empty, pioneer, orders.recruiting,
                        orders.scouting, residents, food, next));
    }

    public record Book(UUID town, long revision, Result result, Offer offer, State state, Stock timber, Stock stone,
                       Yard yard, Watch watch, Settlement settlement, List<Resident> people, List<Lack> lacking) implements CustomPacketPayload {
        public static final Book EMPTY = new Book(NONE, 0, Result.DENIED, Offer.EMPTY, State.EMPTY, Stock.EMPTY, Stock.EMPTY, Yard.NONE, Watch.NONE, Settlement.NONE, List.of(), List.of());
        public Book {
            people = List.copyOf(people);
            lacking = List.copyOf(lacking);
            if (lacking.size() > 8) throw new IllegalArgumentException("Too many camp shortages");
            if (people.size() > 4) throw new IllegalArgumentException("Too many founding hands");
        }

        public static final Type<Book> TYPE = new Type<>(ExileCommand.id("camp_book"));
        private static final StreamCodec<ByteBuf, List<Resident>> PEOPLE = Resident.CODEC.apply(ByteBufCodecs.list(4));
        private static final StreamCodec<ByteBuf, List<Lack>> BILL = Lack.CODEC.apply(ByteBufCodecs.list(8));
        public static final StreamCodec<ByteBuf, Book> CODEC = StreamCodec.of((b, m) -> {
            UUIDUtil.STREAM_CODEC.encode(b, m.town);
            b.writeLong(m.revision).writeByte(m.result.ordinal());
            Offer.CODEC.encode(b, m.offer);
            State.CODEC.encode(b, m.state);
            Stock.CODEC.encode(b, m.timber);
            Stock.CODEC.encode(b, m.stone);
            Yard.CODEC.encode(b, m.yard);
            Watch.CODEC.encode(b, m.watch);
            Settlement.CODEC.encode(b, m.settlement);
            PEOPLE.encode(b, m.people);
            BILL.encode(b, m.lacking);
        }, b -> new Book(UUIDUtil.STREAM_CODEC.decode(b), b.readLong(), Result.values()[b.readUnsignedByte()],
                Offer.CODEC.decode(b), State.CODEC.decode(b), Stock.CODEC.decode(b), Stock.CODEC.decode(b), Yard.CODEC.decode(b),
                Watch.CODEC.decode(b), Settlement.CODEC.decode(b), PEOPLE.decode(b), BILL.decode(b)));
        @Override public Type<Book> type() { return TYPE; }
    }

    public record Order(Act act, UUID town, long revision, long bed, String food, boolean builder) implements CustomPacketPayload {
        public static Order ask() { return new Order(Act.ASK, NONE, 0, 0, "", false); }

        public static Order from(Book book, Act act) {
            var offer = act == Act.INVITE ? book.offer() : Offer.EMPTY;
            return new Order(act, book.town(), book.revision(), offer.bed(), offer.food(), offer.builder());
        }

        public static final Type<Order> TYPE = new Type<>(ExileCommand.id("camp_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(
                ByteBufCodecs.idMapper(i -> Act.values()[i], Act::ordinal), Order::act, UUIDUtil.STREAM_CODEC, Order::town,
                ByteBufCodecs.VAR_LONG, Order::revision, ByteBufCodecs.VAR_LONG, Order::bed, ID, Order::food, FLAG, Order::builder, Order::new);
        @Override public Type<Order> type() { return TYPE; }
    }

    static void register(PayloadRegistrar r) {
        r.playToClient(Book.TYPE, Book.CODEC, (m, ctx) -> ctx.enqueueWork(() -> ClientBridge.camp(m)));
        r.playToServer(Order.TYPE, Order.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            var session = Sessions.civic(p);
            if (session == null) return;
            var page = PostRules.commons() ? CommonsCamp.order(p, session, m) : Book.EMPTY;
            PacketDistributor.sendToPlayer(p, page);
            if (page.result() != Result.DENIED && p.connection.hasChannel(WorkDirectory.Roll.TYPE)) {
                var roll = com.cybersicilian.exile_command.compat.CommonsSkills.roll(p, session, page);
                if (roll != null) PacketDistributor.sendToPlayer(p, roll);
            }
        }));
    }
}
