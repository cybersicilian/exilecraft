package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.work.ShiftIssue;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsSkills;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** A reviewed assignment to a free workplace. The same pin applies with or without an unfilled minimum. */
public final class PostingNetwork {
    private PostingNetwork() {}
    private static final StreamCodec<ByteBuf, String> ID = ByteBufCodecs.stringUtf8(64);
    private static final StreamCodec<ByteBuf, Integer> N = ByteBufCodecs.VAR_INT;

    public record Opening(int people, int posts, int pinned, int revision, String skill) {
        static final StreamCodec<ByteBuf, Opening> CODEC = StreamCodec.composite(N, Opening::people, N, Opening::posts,
                N, Opening::pinned, N, Opening::revision, ID, Opening::skill, Opening::new);
        /** A seat can be staffed by name before raising the minimum, which would immediately draft someone.
         * Leave a waiting reservation alone. Both sides separately check the availability of a real workplace. */
        public static boolean canChoose(JobNetwork.Row row) {
            return row != null && !row.duty() && !row.closed() && row.lack().isEmpty()
                    && (row.pinned() <= row.people() || row.pinned() < row.posts());
        }

        public boolean fits(JobNetwork.Book book, JobNetwork.Row row, String trade, String actualSkill) {
            return canChoose(row) && !book.changed() && book.pinVersion() == revision && row.trade().equals(trade)
                    && !skill.isBlank() && skill.equals(actualSkill) && row.people() == people
                    && row.posts() == posts && row.pinned() == pinned;
        }
    }

    public record Post(WorkDirectory.Find find, Opening before) implements CustomPacketPayload {
        public static final Type<Post> TYPE = new Type<>(ExileCommand.id("fill_opening"));
        static final StreamCodec<ByteBuf, Post> CODEC = StreamCodec.composite(
                WorkDirectory.Find.CODEC, Post::find, Opening.CODEC, Post::before, Post::new);
        @Override public Type<Post> type() { return TYPE; }
    }

    public record Follow(UUID town, UUID worker, String trade, int serial) implements CustomPacketPayload {
        public static final Type<Follow> TYPE = new Type<>(ExileCommand.id("follow_post"));
        static final StreamCodec<ByteBuf, Follow> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Follow::town,
                UUIDUtil.STREAM_CODEC, Follow::worker, ID, Follow::trade, N, Follow::serial, Follow::new);
        @Override public Type<Follow> type() { return TYPE; }
    }

    public record Yield(String good, double units) {
        static final StreamCodec<ByteBuf, Yield> CODEC = StreamCodec.composite(
                ID, Yield::good, ByteBufCodecs.DOUBLE, Yield::units, Yield::new);
    }

    public record Crew(int filled, int posts, Optional<ShiftIssue> issue) {
        public Crew(int filled,int posts) { this(filled,posts,Optional.empty()); }
        private static final StreamCodec<ByteBuf, ShiftIssue> STOP = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(16).map(ShiftIssue.Kind::valueOf,ShiftIssue.Kind::name),ShiftIssue::kind,
                ID,ShiftIssue::subject,ShiftIssue::new);
        static final StreamCodec<ByteBuf, Crew> CODEC = StreamCodec.composite(N, Crew::filled, N, Crew::posts,
                ByteBufCodecs.optional(STOP),Crew::issue,Crew::new);
    }

    public record Reading(Follow post, long day, boolean accepted, boolean pinned, boolean assigned, Optional<Yield> made,
                          Crew crew) implements CustomPacketPayload {
        public Reading(Follow post, long day, boolean accepted, boolean pinned, boolean assigned, Optional<Yield> made) {
            this(post, day, accepted, pinned, assigned, made, new Crew(-1,-1));
        }
        public static final Type<Reading> TYPE = new Type<>(ExileCommand.id("post_reading"));
        private static final StreamCodec<ByteBuf, Optional<Yield>> MADE = ByteBufCodecs.optional(Yield.CODEC);
        static final StreamCodec<ByteBuf, Reading> CODEC = StreamCodec.of((b,r) -> {
            Follow.CODEC.encode(b,r.post);
            ByteBufCodecs.VAR_LONG.encode(b,r.day);
            b.writeBoolean(r.accepted).writeBoolean(r.pinned).writeBoolean(r.assigned);
            MADE.encode(b,r.made);
            Crew.CODEC.encode(b,r.crew);
        }, b -> new Reading(Follow.CODEC.decode(b), ByteBufCodecs.VAR_LONG.decode(b), b.readBoolean(),
                b.readBoolean(), b.readBoolean(), MADE.decode(b), Crew.CODEC.decode(b)));
        @Override public Type<Reading> type() { return TYPE; }
    }

    static void register(PayloadRegistrar r) {
        r.playToClient(Reading.TYPE, Reading.CODEC, (m, ctx) -> ctx.enqueueWork(() -> ClientBridge.reading(m)));
        r.playToServer(Follow.TYPE, Follow.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) read(p, m, false);
        }));
        r.playToServer(Post.TYPE, Post.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            var request = m.find().request();
            var session = Sessions.civic(p);
            var change = request.change().orElse(null);
            if (session == null || p.serverLevel().dimension() != session.dimension()
                    || !PostRules.commons() || !p.connection.hasChannel(Reading.TYPE)
                    || !m.find().filter().free() || request.order().isPresent()
                    || change == null || change.release() || !change.before().isEmpty()) {
                PacketDistributor.sendToPlayer(p, SkillNetwork.Book.unavailable(request));
                return;
            }
            var book = CommonsSkills.request(p, session, request, m.find().filter(), m.before());
            if (!book.header().changed() && book.header().mayEdit()) {
                var q = request.query();
                read(p, new Follow(q.town(), change.worker(), q.trade(), request.serial()), true);
            }
            PacketDistributor.sendToPlayer(p, book);
        }));
    }

    private static void read(ServerPlayer p, Follow m, boolean accepted) {
        var session = Sessions.civic(p);
        if (session == null || p.serverLevel().dimension() != session.dimension() || !PostRules.commons()
                || !p.connection.hasChannel(Reading.TYPE)) return;
        var result = CommonsSkills.reading(p, session, m, accepted);
        if (result != null) PacketDistributor.sendToPlayer(p, result);
    }
}
