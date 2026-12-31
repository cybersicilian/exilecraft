package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.ExileCommand;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Optional v15 companions. No world coordinates, new order types, or changes to existing books. */
public final class WorkDirectory {
    private WorkDirectory() {}
    private static final StreamCodec<ByteBuf, String> ID = ByteBufCodecs.stringUtf8(64);

    /** beds is -1 until a successful room survey. Counts must describe the same settlement. */
    public record Counts(int people, int beds, int working, int available) {
        static final StreamCodec<ByteBuf, Counts> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Counts::people, ByteBufCodecs.VAR_INT, Counts::beds,
                ByteBufCodecs.VAR_INT, Counts::working, ByteBufCodecs.VAR_INT, Counts::available, Counts::new);
    }

    /** Inspection is independent of enlistment. The server sends no directions or positions. */
    public record Face(UUID worker, CampNetwork.Resident person) {
        static final StreamCodec<ByteBuf, Face> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Face::worker, CampNetwork.Resident.CODEC, Face::person, Face::new);
    }

    /** The marker limit never truncates the roster, the visible population or a staffing total. */
    public record Census(int housed, int asleep, int trades, List<Face> visible) {
        public static final int LIMIT = 128;
        public static final Census NONE = new Census(-1, -1, -1, List.of());
        public Census { visible = List.copyOf(visible); }
        static final StreamCodec<ByteBuf, Census> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Census::housed, ByteBufCodecs.VAR_INT, Census::asleep,
                ByteBufCodecs.VAR_INT, Census::trades, Face.CODEC.apply(ByteBufCodecs.list(LIMIT)), Census::visible, Census::new);
    }

    public record Roll(UUID town, long revision, String name, Counts counts, String vacancy, int missing, Census census)
            implements CustomPacketPayload {
        public Roll(UUID town, long revision, String name, Counts counts, String vacancy, int missing) {
            this(town, revision, name, counts, vacancy, missing, Census.NONE);
        }

        /** Sight and movement are not terms of a posting. */
        public boolean sameOrders(Roll other) {
            return other != null && town.equals(other.town) && revision == other.revision
                    && counts.equals(other.counts) && vacancy.equals(other.vacancy) && missing == other.missing;
        }

        public static final Type<Roll> TYPE = new Type<>(ExileCommand.id("charter_roll"));
        static final StreamCodec<ByteBuf, Roll> CODEC = StreamCodec.of((b,r) -> {
            UUIDUtil.STREAM_CODEC.encode(b,r.town);
            ByteBufCodecs.VAR_LONG.encode(b,r.revision);
            ID.encode(b,r.name);
            Counts.CODEC.encode(b,r.counts);
            ID.encode(b,r.vacancy);
            ByteBufCodecs.VAR_INT.encode(b,r.missing);
            Census.CODEC.encode(b,r.census);
        }, b -> new Roll(UUIDUtil.STREAM_CODEC.decode(b), ByteBufCodecs.VAR_LONG.decode(b), ID.decode(b),
                Counts.CODEC.decode(b), ID.decode(b), ByteBufCodecs.VAR_INT.decode(b), Census.CODEC.decode(b)));
        @Override public Type<Roll> type() { return TYPE; }
    }

    /** A current worker is a point of comparison only, never a second implicit target. */
    public record Peer(UUID worker, String name, int level) {
        static final StreamCodec<ByteBuf, Peer> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Peer::worker,
                ID, Peer::name, ByteBufCodecs.VAR_INT, Peer::level, Peer::new);
    }
    public record Workplace(int free, List<String> inputs, Optional<Peer> peer) {
        static final StreamCodec<ByteBuf, Workplace> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Workplace::free,
                ID.apply(ByteBufCodecs.list(8)), Workplace::inputs, ByteBufCodecs.optional(Peer.CODEC), Workplace::peer,
                Workplace::new);
    }
    public record Trade(String id, String skill, String room, String product, Optional<Workplace> workplace) {
        public Trade(String id, String skill, String room, String product) {
            this(id, skill, room, product, Optional.empty());
        }
        static final StreamCodec<ByteBuf, Trade> CODEC = StreamCodec.composite(
                ID, Trade::id, ID, Trade::skill, ID, Trade::room, ID, Trade::product,
                ByteBufCodecs.optional(Workplace.CODEC), Trade::workplace, Trade::new);
    }

    /** Derived from the same server data and the same bounded sheet as the Jobs table. */
    public static final String ROSTER = "builder";
    public static final int MAX_SKILLS = 512;
    public record Catalog(UUID town, List<Trade> trades, List<String> skills) implements CustomPacketPayload {
        public Catalog(UUID town, List<Trade> trades) { this(town,trades,List.of()); }
        public static final Type<Catalog> TYPE = new Type<>(ExileCommand.id("job_catalog"));
        static final StreamCodec<ByteBuf, Catalog> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Catalog::town,
                Trade.CODEC.apply(ByteBufCodecs.list(JobNetwork.MAX_ROWS)), Catalog::trades,
                ID.apply(ByteBufCodecs.list(MAX_SKILLS)), Catalog::skills, Catalog::new);
        @Override public Type<Catalog> type() { return TYPE; }
    }

    /** Reveal locates the page after filtering and sorting. It never authorizes selection or a change. */
    public record Filter(String name, boolean free, Optional<UUID> reveal) {
        public static final Filter ALL = new Filter("", false, Optional.empty());
        static final StreamCodec<ByteBuf, Filter> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(48), Filter::name, ByteBufCodecs.BOOL, Filter::free,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Filter::reveal, Filter::new);
    }

    public record Find(SkillNetwork.Request request, Filter filter) implements CustomPacketPayload {
        public static final Type<Find> TYPE = new Type<>(ExileCommand.id("worker_find"));
        static final StreamCodec<ByteBuf, Find> CODEC = StreamCodec.composite(
                SkillNetwork.Request.CODEC, Find::request, Filter.CODEC, Find::filter, Find::new);
        @Override public Type<Find> type() { return TYPE; }
    }

    static void register(PayloadRegistrar parent) {
        var r = parent.optional();
        PostingNetwork.register(r);
        r.playToClient(Roll.TYPE, Roll.CODEC, (m, ctx) -> ctx.enqueueWork(() -> ClientBridge.roll(m)));
        r.playToClient(Catalog.TYPE, Catalog.CODEC, (m, ctx) -> ctx.enqueueWork(() -> ClientBridge.catalog(m)));
        r.playToServer(Find.TYPE, Find.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) SkillNetwork.answer(p, m.request(), m.filter());
        }));
    }
}
