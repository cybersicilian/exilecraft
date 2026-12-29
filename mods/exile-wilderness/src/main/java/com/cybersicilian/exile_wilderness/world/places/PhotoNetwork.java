package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.client.AtlasPhotos;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.Util;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A client proposes a comparison on a return visit. No pictures travel before the server
 * confirms a matching visit, image support and budget. Only a choice goes back to that player. */
public final class PhotoNetwork {
    private PhotoNetwork() {}
    private static <P extends CustomPacketPayload> CustomPacketPayload.Type<P> typeOf(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, path));
    }

    public record Offer(int id, String subject) implements CustomPacketPayload {
        public static final Type<Offer> TYPE = typeOf("photo_offer");
        static final StreamCodec<ByteBuf, Offer> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Offer::id, ByteBufCodecs.stringUtf8(36), Offer::subject, Offer::new);
        public Type<Offer> type() { return TYPE; }
    }

    public record Reply(int id, boolean grant, boolean replace) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = typeOf("photo_reply");
        static final StreamCodec<ByteBuf, Reply> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Reply::id, ByteBufCodecs.BOOL, Reply::grant,
                ByteBufCodecs.BOOL, Reply::replace, Reply::new);
        public Type<Reply> type() { return TYPE; }
    }

    // Ordered parts smaller than the serverbound custom payload limit.
    public record Part(int id, int offset, int first, int total, byte[] data) implements CustomPacketPayload {
        public static final Type<Part> TYPE = typeOf("photo_part");
        static final StreamCodec<ByteBuf, Part> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Part::id, ByteBufCodecs.VAR_INT, Part::offset,
                ByteBufCodecs.VAR_INT, Part::first, ByteBufCodecs.VAR_INT, Part::total,
                ByteBufCodecs.byteArray(PhotoPair.PART), Part::data, Part::new);
        public Type<Part> type() { return TYPE; }
    }

    private record Visit(int id, PlaceView subject, long start, PhotoPair pair) {}
    private static final Map<ServerPlayer, Visit> visits = new WeakHashMap<>();

    static void register(RegisterPayloadHandlersEvent event) {
        var reg = event.registrar("1").optional();
        reg.playToServer(Offer.TYPE, Offer.CODEC, (m, c) -> c.enqueueWork(() -> offer((ServerPlayer)c.player(), m)));
        reg.playToServer(Part.TYPE, Part.CODEC, (m, c) -> c.enqueueWork(() -> receive((ServerPlayer)c.player(), m)));
        reg.playToClient(Reply.TYPE, Reply.CODEC, (m, c) -> c.enqueueWork(() -> AtlasPhotos.reply(m)));
    }

    private static PlaceView here(ServerPlayer player) {
        return PlaceView.of(player.level().dimension().location().toString(), PlaceDiscovery.current(player));
    }

    private static void offer(ServerPlayer player, Offer offer) {
        var connection = player.connection.getConnection();
        if (player.isSpectator() || !(connection.isMemoryConnection() || connection.isEncrypted())
                || !ToClient.canReceive(player, Reply.TYPE)) return;
        long now = Util.getMillis();
        Visit last = visits.get(player);
        if (last != null && now - last.start < 5000) return;
        PlaceView subject = here(player);
        if (subject == null || !subject.id().equals(offer.subject())) return;
        boolean enabled = ExileServices.judge().canCompareImages();
        Visit visit = new Visit(offer.id(), subject, now, enabled ? new PhotoPair() : null);
        visits.put(player, visit);
        if (enabled) {
            // A client may leave in the middle of an upload. Drop partial bytes even without another packet.
            int id = offer.id();
            CompletableFuture.delayedExecutor(15, TimeUnit.SECONDS, player.server).execute(() -> {
                Visit active = visits.get(player);
                if (active != null && active.id == id && active.start == now && active.pair != null)
                    visits.remove(player);
            });
        }
        ToClient.send(player, new Reply(offer.id(), enabled, false));
    }

    private static void receive(ServerPlayer player, Part part) {
        Visit v = visits.get(player);
        if (v == null || v.id != part.id() || v.pair == null) return;
        boolean valid = Util.getMillis() - v.start < 15000 && !player.isSpectator()
                && v.pair.add(part.offset(), part.first(), part.total(), part.data());
        if (valid && !v.pair.complete()) return;
        Visit pending = new Visit(v.id, v.subject, v.start, null);
        visits.put(player, pending);
        if (!valid || !v.subject.equals(here(player))) {
            ToClient.send(player, new Reply(v.id, false, false));
            return;
        }
        var server = player.server;
        var judge = ExileServices.judge();
        CompletableFuture.supplyAsync(() -> v.subject.prefersNew(judge, v.pair.first(), v.pair.second()), Util.ioPool())
                .thenCompose(result -> result).completeOnTimeout(false, 30, TimeUnit.SECONDS).exceptionally(error -> false)
                .thenAcceptAsync(replace -> {
                    if (visits.get(player) == pending && server.getPlayerList().getPlayer(player.getUUID()) == player)
                        ToClient.send(player, new Reply(v.id, false, replace && judge == ExileServices.judge()));
                }, server);
    }
}
