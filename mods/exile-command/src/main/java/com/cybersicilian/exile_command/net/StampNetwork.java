package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.growth.Stamps;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The post's template tray (docs/plans/command-post-rts.md phase 7, #1925): the view asks for the buildings its town
 * may stamp, and stamps one centred on a ground spot, turned a quarter at a time ({@link Stamps}). The spot must be in
 * the post's sight, as every order is. The town's book comes back after each order, with what each template still
 * lacks in the stores. A capture order boxes a building on the town's ground and keeps a copy the tray offers after
 * the pack's ({@link TownTemplates}, #3188). Without Commons there is no town to build for.
 */
public final class StampNetwork {
    private StampNetwork() {}

    /** The most templates sent to a view. */
    public static final int MAX_ROWS = 16;

    /** One template: its blueprint id, the item it is drawn by ("" for none), its footprint unturned, and how many items the stores lack for it. */
    public record Row(String id, String icon, int width, int depth, int lacking) {
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Row::id,
                ByteBufCodecs.stringUtf8(128), Row::icon, ByteBufCodecs.VAR_INT, Row::width, ByteBufCodecs.VAR_INT, Row::depth,
                ByteBufCodecs.VAR_INT, Row::lacking, Row::new);
    }

    /** Server to client: the post's town's templates; {@code town} false when the post stands in no town. */
    public record Book(boolean town, List<Row> rows) implements CustomPacketPayload {
        public static final Book NONE = new Book(false, List.of());
        public static final Type<Book> TYPE = new Type<>(ExileCommand.id("stamp_book"));
        public static final StreamCodec<ByteBuf, Book> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Book::town,
                Row.CODEC.apply(ByteBufCodecs.list(MAX_ROWS)), Book::rows, Book::new);

        @Override
        public Type<Book> type() { return TYPE; }
    }

    /** Client to server: stamp template {@code id} centred on {@code at}, turned {@code turns} quarters; an empty id only asks for the book. */
    public record Order(String id, BlockPos at, int turns) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(ExileCommand.id("stamp_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(128), Order::id,
                BlockPos.STREAM_CODEC, Order::at, ByteBufCodecs.VAR_INT, Order::turns, Order::new);

        @Override
        public Type<Order> type() { return TYPE; }
    }

    /** Client to server: keep a copy of the building boxed between ground spots {@code a} and {@code b} (#3188). */
    public record Capture(BlockPos a, BlockPos b) implements CustomPacketPayload {
        public static final Type<Capture> TYPE = new Type<>(ExileCommand.id("stamp_capture"));
        public static final StreamCodec<ByteBuf, Capture> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Capture::a,
                BlockPos.STREAM_CODEC, Capture::b, Capture::new);

        @Override
        public Type<Capture> type() { return TYPE; }
    }

    static void register(PayloadRegistrar r) {
        r.playToServer(Capture.TYPE, Capture.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) capture(p, msg);
        }));
        r.playToClient(Book.TYPE, Book.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.stamps(msg)))
                .playToServer(Order.TYPE, Order.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) order(p, msg);
                }));
    }

    /** The post's town's templates, or {@link Book#NONE} without Commons or a town round the post. */
    public static Book book(ServerLevel level, BlockPos post) {
        if (!PostRules.commons()) return Book.NONE;
        Optional<CommonsTowns.View> town = Stamps.townAt(level, post);
        if (town.isEmpty()) return Book.NONE;
        List<Row> rows = new ArrayList<>();
        for (Stamps.Template t : Stamps.catalogue(level, town.get())) {
            if (rows.size() >= MAX_ROWS) break;
            int lacking = Stamps.lacking(level, town.get(), t).values().stream().mapToInt(Integer::intValue).sum();
            rows.add(new Row(t.blueprint().id().toString(), t.blueprint().icon(), t.first().size().getX(), t.first().size().getZ(), lacking));
        }
        return new Book(true, rows);
    }

    private static void order(ServerPlayer p, Order msg) {
        Sessions.Session s = Sessions.get(p);
        if (s == null || p.serverLevel().dimension() != s.dimension()) return;
        ServerLevel level = p.serverLevel();
        if (!msg.id().isEmpty() && !stamp(p, s, msg)) {
            Cue.no(p, msg.at(), Why.PLACE);
            return;
        }
        PacketDistributor.sendToPlayer(p, book(level, s.post()));
    }

    /** Keeps a copy of the boxed building when the post can see both corners and the box is the town's. */
    private static void capture(ServerPlayer p, Capture msg) {
        Sessions.Session s = Sessions.get(p);
        if (s == null || p.serverLevel().dimension() != s.dimension() || !PostRules.commons()) return;
        ServerLevel level = p.serverLevel();
        Optional<CommonsTowns.View> town = Stamps.townAt(level, s.post());
        Lookout look = PostRules.lookout(level, p, s.post(), s.range());
        boolean kept = town.isPresent() && look.reachesBlock(level, msg.a().below()) && look.reachesBlock(level, msg.b().below())
                && com.cybersicilian.exile_command.role.growth.TownTemplates.get(level)
                        .capture(level, town.get(), msg.a(), msg.b(), Math.min(town.get().act(), 9)).isPresent();
        if (!kept) Cue.no(p, msg.a(), Why.PLACE);
        PacketDistributor.sendToPlayer(p, book(level, s.post()));
    }

    /** Stamps the order's template when the post can see its spot and it can stand there. */
    private static boolean stamp(ServerPlayer p, Sessions.Session s, Order msg) {
        ServerLevel level = p.serverLevel();
        ResourceLocation id = ResourceLocation.tryParse(msg.id());
        if (id == null || !PostRules.commons() || !level.isLoaded(msg.at())) return false;
        Optional<CommonsTowns.View> town = Stamps.townAt(level, s.post());
        if (town.isEmpty()) return false;
        Optional<Stamps.Template> t = Stamps.template(level, town.get(), id);
        if (t.isEmpty()) return false;
        BlockPos ground = new BlockPos(msg.at().getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, msg.at().getX(), msg.at().getZ()),
                msg.at().getZ());
        Lookout look = PostRules.lookout(level, p, s.post(), s.range());
        if (!look.reachesBlock(level, ground.below())) return false;
        return Stamps.stamp(level, town.get(), t.get(), msg.at().getX(), msg.at().getZ(), msg.turns()).isPresent();
    }
}
