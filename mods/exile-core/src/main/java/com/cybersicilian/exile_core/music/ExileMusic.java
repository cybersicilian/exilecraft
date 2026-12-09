package com.cybersicilian.exile_core.music;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The server's side of the music director (#1256): code that knows where a player is or what they face pushes a track
 * onto one of their {@link MusicLayer}s under a key of its own, and pops it when that ends. The client keeps every
 * pushed track; the highest layer's latest push plays ({@code music/client/MusicDirector}). A track is a sound event,
 * {@code exile_core:music.<id>} ({@code docs/music.md} rule 11); one the client has no sound for plays nothing and
 * leaves vanilla's music alone.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ExileMusic {
    /** One push (a track) or pop (none) of a keyed track on a layer; {@code fade} in ticks, or -1 for the layer's own. */
    public record Push(MusicLayer layer, String key, Optional<ResourceLocation> track, int fade)
            implements CustomPacketPayload {
        public static final Type<Push> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "music"));
        public static final StreamCodec<ByteBuf, Push> CODEC = StreamCodec.composite(
                ByteBufCodecs.idMapper(i -> MusicLayer.values()[i], MusicLayer::ordinal), Push::layer,
                ByteBufCodecs.STRING_UTF8, Push::key,
                ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs::optional), Push::track,
                ByteBufCodecs.VAR_INT, Push::fade, Push::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** What the client wants to hear: the top layer's latest track. */
    public record Wanted(MusicLayer layer, ResourceLocation track) {}

    private static final Map<MusicLayer, LinkedHashMap<String, ResourceLocation>> CLIENT = new EnumMap<>(MusicLayer.class);
    private static int clientFade = -1;

    private ExileMusic() {}

    /**
     * A track that plays nothing: the layer holding it stops the music under it, and vanilla's, for as long as it is
     * held (a place gone quiet, such as the Keeper's Hall after the Keeper falls). It has no sound event.
     */
    public static final ResourceLocation SILENCE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "music.silence");

    /** The sound event of a track in {@code docs/music.md}'s list, by its id ({@code "S03"}). */
    public static ResourceLocation track(String id) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "music." + id.toLowerCase(java.util.Locale.ROOT));
    }

    /** Plays {@code track} on the player's {@code layer} under {@code key}, replacing what that key held. */
    public static void push(ServerPlayer player, MusicLayer layer, String key, ResourceLocation track) {
        ToClient.send(player, new Push(layer, key, Optional.of(track), -1));
    }

    /** Ends what {@code key} holds on the player's {@code layer}, with the layer's own fade. */
    public static void pop(ServerPlayer player, MusicLayer layer, String key) {
        pop(player, layer, key, -1);
    }

    /** As {@link #pop(ServerPlayer, MusicLayer, String)}, fading over {@code fadeTicks} (0 for a hard stop). */
    public static void pop(ServerPlayer player, MusicLayer layer, String key, int fadeTicks) {
        ToClient.send(player, new Push(layer, key, Optional.empty(), fadeTicks));
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(Push.TYPE, Push.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> received(msg)));
    }

    // ---- the client's copy, read by the director each tick (plain data: no client classes here) ----------------

    static void received(Push msg) {
        LinkedHashMap<String, ResourceLocation> keys = CLIENT.computeIfAbsent(msg.layer(), l -> new LinkedHashMap<>());
        keys.remove(msg.key()); // a push moves to the end: the latest wins
        msg.track().ifPresent(t -> keys.put(msg.key(), t));
        if (msg.track().isEmpty() && msg.fade() >= 0) {
            clientFade = msg.fade();
        }
    }

    /** The top layer's latest track, or null when no layer holds one. */
    public static Wanted clientWanted() {
        for (MusicLayer layer : MusicLayer.values()) {
            LinkedHashMap<String, ResourceLocation> keys = CLIENT.get(layer);
            if (keys != null && !keys.isEmpty()) {
                return new Wanted(layer, keys.lastEntry().getValue());
            }
        }
        return null;
    }

    /** A fade a pop asked for, once; -1 when none did. */
    public static int takeClientFade() {
        int f = clientFade;
        clientFade = -1;
        return f;
    }

    /** Forgets every pushed track (leaving a world). */
    public static void clientClear() {
        CLIENT.clear();
        clientFade = -1;
    }
}
