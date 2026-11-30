package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.JudgeService.View;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.room.RoomViews;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Pictures of a room for the judge. The server can't render, so on a close call that is already going to the judge
 * it asks one player standing in the room for a few renders of what they see; their client sends small PNGs back in
 * parts. If nobody is in the room, the player walks out, or nothing arrives in
 * {@link RoomViews#WAIT_MS}, the judge gets the block data alone. The pictures only go to the server-side judge,
 * never to other players, and are not stored.
 */
public final class RoomViewNetwork {
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final Map<Integer, Pending> PENDING = new ConcurrentHashMap<>();

    private record Pending(UUID player, RoomViews.Assembler parts, CompletableFuture<List<View>> result) {
    }

    private RoomViewNetwork() {
    }

    /** Server to client: please take pictures of this room. */
    public record Request(int id, BlockPos min, BlockPos max) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ExileCommons.id("room_view_request"));
        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Request::id,
                BlockPos.STREAM_CODEC, Request::min,
                BlockPos.STREAM_CODEC, Request::max,
                Request::new);

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    /** Client to server: one part of one picture. */
    public record Part(int id, int view, int part, int count, byte[] data) implements CustomPacketPayload {
        public static final Type<Part> TYPE = new Type<>(ExileCommons.id("room_view_part"));
        public static final StreamCodec<ByteBuf, Part> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Part::id,
                ByteBufCodecs.VAR_INT, Part::view,
                ByteBufCodecs.VAR_INT, Part::part,
                ByteBufCodecs.VAR_INT, Part::count,
                ByteBufCodecs.byteArray(RoomViews.PART_BYTES), Part::data,
                Part::new);

        @Override
        public Type<Part> type() {
            return TYPE;
        }
    }

    /** Client to server: finished (or the player left the room); use what arrived. */
    public record Done(int id) implements CustomPacketPayload {
        public static final Type<Done> TYPE = new Type<>(ExileCommons.id("room_view_done"));
        public static final StreamCodec<ByteBuf, Done> CODEC = ByteBufCodecs.VAR_INT.map(Done::new, Done::id);

        @Override
        public Type<Done> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToClient(Request.TYPE, Request.CODEC, RoomViewNetwork::onRequest);
        r.playToServer(Part.TYPE, Part.CODEC, RoomViewNetwork::onPart);
        r.playToServer(Done.TYPE, Done.CODEC, RoomViewNetwork::onDone);
    }

    /** The live picture source for {@link com.cybersicilian.exile_commons.room.RoomJudge} (wired in #27). */
    public static final RoomViews.Source SOURCE = (room, where) -> {
        CompletableFuture<List<View>> result = new CompletableFuture<>();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            result.complete(List.of());
            return result;
        }
        server.execute(() -> {
            ServerPlayer player = pickPlayer(server, where);
            if (player == null) {
                result.complete(List.of());
                return;
            }
            int id = NEXT_ID.getAndIncrement();
            PENDING.put(id, new Pending(player.getUUID(), new RoomViews.Assembler(), result));
            // However the wait ends (done, refused, or the judge's timeout), forget the request.
            result.whenComplete((v, t) -> PENDING.remove(id));
            ToClient.send(player, new Request(id,
                    new BlockPos(where.minX(), where.minY(), where.minZ()),
                    new BlockPos(where.maxX(), where.maxY(), where.maxZ())));
        });
        return result;
    };

    /** A player inside the room, nearest its middle; spectators are skipped. */
    private static ServerPlayer pickPlayer(MinecraftServer server, RoomViews.Place where) {
        ResourceLocation dim = ResourceLocation.tryParse(where.dimension());
        if (dim == null) {
            return null;
        }
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        if (level == null) {
            return null;
        }
        double cx = (where.minX() + where.maxX() + 1) / 2.0;
        double cz = (where.minZ() + where.maxZ() + 1) / 2.0;
        return level.players().stream()
                .filter(p -> !p.isSpectator() && where.contains(p.getX(), p.getY(), p.getZ()))
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(cx, p.getY(), cz)))
                .orElse(null);
    }

    private static void onRequest(Request request, IPayloadContext ctx) {
        ctx.enqueueWork(() -> com.cybersicilian.exile_commons.client.RoomViewCapture.request(request));
    }

    private static void onPart(Part part, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Pending p = PENDING.get(part.id());
            if (p == null || !p.player().equals(ctx.player().getUUID())) {
                return;
            }
            if (!p.parts().add(part.view(), part.part(), part.count(), part.data())) {
                p.result().complete(List.of());
            }
        });
    }

    private static void onDone(Done done, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Pending p = PENDING.get(done.id());
            if (p != null && p.player().equals(ctx.player().getUUID())) {
                p.result().complete(p.parts().views());
            }
        });
    }

    /** Dimension id of a level, as {@link RoomViews.Place} stores it. */
    public static String dimension(Level level) {
        return level.dimension().location().toString();
    }
}
