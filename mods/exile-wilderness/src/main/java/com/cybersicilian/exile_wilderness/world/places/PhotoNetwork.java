package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.client.AtlasPhotos;
import com.cybersicilian.exile_wilderness.world.places.PlaceAlbum.Site;
import io.netty.buffer.ByteBuf;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Shared world album. The server verifies both a genuine arrival before writing and
 * a known discovery before reading. Neither private pins nor player files are accepted. */
@EventBusSubscriber(modid = ExileWilderness.MODID)
public final class PhotoNetwork {
    private PhotoNetwork() {}
    private static <P extends CustomPacketPayload> CustomPacketPayload.Type<P> typeOf(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "album_" + path));
    }

    /** An opaque site token follows the server's location transitions, including namesakes. */
    public record Arrival(String dimension, String subject) implements CustomPacketPayload {
        public static final Type<Arrival> TYPE = typeOf("arrival");
        static final StreamCodec<ByteBuf, Arrival> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Arrival::dimension, ByteBufCodecs.stringUtf8(36), Arrival::subject, Arrival::new);
        public Type<Arrival> type() { return TYPE; }
    }

    static void arrived(ServerPlayer player, Site site) {
        ToClient.send(player, new Arrival(player.level().dimension().location().toString(), site == null ? "" : site.id()));
    }

    public record Offer(int id, String subject) implements CustomPacketPayload {
        public static final Type<Offer> TYPE = typeOf("offer");
        static final StreamCodec<ByteBuf, Offer> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Offer::id, ByteBufCodecs.stringUtf8(36), Offer::subject, Offer::new);
        public Type<Offer> type() { return TYPE; }
    }

    public record Grant(int id) implements CustomPacketPayload {
        public static final Type<Grant> TYPE = typeOf("grant");
        static final StreamCodec<ByteBuf, Grant> CODEC = ByteBufCodecs.VAR_INT.map(Grant::new, Grant::id);
        public Type<Grant> type() { return TYPE; }
    }

    public record Part(int id, int offset, int total, byte[] data) implements CustomPacketPayload {
        public static final Type<Part> TYPE = typeOf("part");
        static final StreamCodec<ByteBuf, Part> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Part::id, ByteBufCodecs.VAR_INT, Part::offset,
                ByteBufCodecs.VAR_INT, Part::total, ByteBufCodecs.byteArray(PhotoUpload.PART), Part::data, Part::new);
        public Type<Part> type() { return TYPE; }
    }

    public record Look(int id, String name, int kind, int x, int z) implements CustomPacketPayload {
        public static final Type<Look> TYPE = typeOf("look");
        static final StreamCodec<ByteBuf, Look> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Look::id, ByteBufCodecs.stringUtf8(128), Look::name,
                ByteBufCodecs.VAR_INT, Look::kind, ByteBufCodecs.VAR_INT, Look::x,
                ByteBufCodecs.VAR_INT, Look::z, Look::new);
        public Type<Look> type() { return TYPE; }
    }

    /** ID zero invalidates a displayed view without broadcasting any discovery or coordinates. */
    public record Picture(int id, byte[] png) implements CustomPacketPayload {
        public static final Type<Picture> TYPE = typeOf("picture");
        static final StreamCodec<ByteBuf, Picture> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Picture::id, ByteBufCodecs.byteArray(PlaceView.MAX_BYTES), Picture::png, Picture::new);
        public Type<Picture> type() { return TYPE; }
    }

    private record Visit(int id, Site site, long start, PhotoUpload upload) {}
    private static final Map<ServerPlayer, Visit> visits = new WeakHashMap<>();
    private record Read(long start, Site site) {}
    private static final Map<ServerPlayer, Read> reads = new WeakHashMap<>();
    private static final Map<MinecraftServer, PlaceAlbum> worlds = new WeakHashMap<>();

    static void register(RegisterPayloadHandlersEvent event) {
        var reg = event.registrar("1").optional();
        reg.playToServer(Offer.TYPE, Offer.CODEC, (m, c) -> c.enqueueWork(() -> offer((ServerPlayer)c.player(), m)));
        reg.playToServer(Part.TYPE, Part.CODEC, (m, c) -> c.enqueueWork(() -> receive((ServerPlayer)c.player(), m)));
        reg.playToServer(Look.TYPE, Look.CODEC, (m, c) -> c.enqueueWork(() -> look((ServerPlayer)c.player(), m)));
        reg.playToClient(Arrival.TYPE, Arrival.CODEC, (m, c) -> c.enqueueWork(() -> AtlasPhotos.arrived(m)));
        reg.playToClient(Grant.TYPE, Grant.CODEC, (m, c) -> c.enqueueWork(() -> AtlasPhotos.grant(m)));
        reg.playToClient(Picture.TYPE, Picture.CODEC, (m, c) -> c.enqueueWork(() -> AtlasPhotos.picture(m)));
    }

    private static PlaceAlbum album(MinecraftServer server) {
        return worlds.computeIfAbsent(server, s -> new PlaceAlbum(s.getWorldPath(LevelResource.ROOT),
                Util.ioPool(), ExileServices::judge));
    }

    @SubscribeEvent
    static void stop(ServerStoppingEvent e) {
        PlaceAlbum old = worlds.remove(e.getServer());
        if (old != null) old.close();
        sheets.clear();
        visits.clear();
        reads.clear();
    }

    @SubscribeEvent
    static void expire(ServerTickEvent.Post e) {
        if (!visits.isEmpty() && e.getServer().getTickCount() % 100 == 0) {
            long cutoff = Util.getMillis() - 15000;
            visits.values().removeIf(v -> v.start < cutoff);
        }
    }

    private static final Map<ServerPlayer, PhotoIndex> sheets = new WeakHashMap<>();

    static void lettered(ServerPlayer player, int id, String dimension, List<PlaceMaps.Placed> visible) {
        sheets.computeIfAbsent(player, p -> new PhotoIndex()).lettered(id, dimension, visible);
    }

    private static void offer(ServerPlayer player, Offer offer) {
        var connection = player.connection.getConnection();
        if (player.isSpectator() || !(connection.isMemoryConnection() || connection.isEncrypted())
                || !ToClient.canReceive(player, Grant.TYPE)) return;
        long now = Util.getMillis();
        Visit last = visits.get(player);
        if (last != null && now - last.start < 3000) return;
        Site site = PlaceDiscovery.photo(player);
        if (site == null || !site.id().equals(offer.subject())) return;
        visits.put(player, new Visit(offer.id(), site, now, null));
        PlaceAlbum album = album(player.server);
        CompletableFuture.supplyAsync(() -> album.wants(site), Util.ioPool()).thenAcceptAsync(wanted -> {
            Visit v = visits.get(player);
            if (!wanted || v == null || v.start != now || v.id != offer.id() || !site.equals(PlaceDiscovery.photo(player))) return;
            visits.put(player, new Visit(v.id, site, now, new PhotoUpload()));
            ToClient.send(player, new Grant(v.id));
        }, player.server);
    }

    private static void receive(ServerPlayer player, Part part) {
        Visit v = visits.get(player);
        if (v == null || v.id != part.id() || v.upload == null) return;
        boolean valid = Util.getMillis() - v.start < 15000 && !player.isSpectator()
                && v.upload.add(part.offset(), part.total(), part.data());
        if (valid && v.upload.complete() == null) return;
        visits.put(player, new Visit(v.id, v.site, v.start, null));
        if (!valid || !v.site.equals(PlaceDiscovery.photo(player))) return;
        MinecraftServer server = player.server;
        album(server).submit(v.site, v.upload.complete()).thenAcceptAsync(changed -> {
            if (!changed) return;
            for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
                Read read = reads.get(viewer);
                if (read != null && v.site.equals(read.site)) ToClient.send(viewer, new Picture(0, new byte[0]));
            }
        }, server);
    }

    private static void look(ServerPlayer player, Look request) {
        long now = Util.getMillis();
        PhotoIndex index = sheets.get(player);
        Read prior = reads.get(player);
        if (index == null || request.id() <= 0 || request.kind() < 0 || request.kind() >= PlaceView.Kind.values().length
                || !ToClient.canReceive(player, Picture.TYPE) || (prior != null && now - prior.start < 250)) return;
        var subject = new PlaceView(player.level().dimension().location().toString(),
                PlaceView.Kind.values()[request.kind()], request.name());
        Site site = index.known(subject, request.x(), request.z());
        reads.put(player, new Read(now, site));
        if (site == null) return;
        PlaceAlbum album = album(player.server);
        CompletableFuture.supplyAsync(() -> {
            try { return album.read(site); }
            catch (IOException e) { return new byte[0]; }
        }, Util.ioPool()).thenAcceptAsync(bytes -> {
            if (reads.containsKey(player) && reads.get(player).start == now && player.server.getPlayerList().getPlayer(player.getUUID()) == player)
                ToClient.send(player, new Picture(request.id(), bytes));
        }, player.server);
    }
}
