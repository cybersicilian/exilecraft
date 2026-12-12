package com.cybersicilian.exile_core.music;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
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
 * leaves vanilla's music alone. It also ducks the music ({@link #duck}): what must be heard over the score holds it a
 * few dB down for a while (a boss's tell, a voice).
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

    /** Holds the music {@code db} decibels down for {@code ticks} under {@code key}, replacing what that key held. */
    public record Duck(String key, float db, int ticks) implements CustomPacketPayload {
        public static final Type<Duck> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "music_duck"));
        public static final StreamCodec<ByteBuf, Duck> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Duck::key,
                ByteBufCodecs.FLOAT, Duck::db,
                ByteBufCodecs.VAR_INT, Duck::ticks, Duck::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A boss's tell dips the music this far, for as long as it winds up ({@code score-and-scenes.md} "the mix"). */
    public static final float TELL_DB = 4f;
    /** A voice near you (a {@code Cue.say} bubble, a log read aloud) dips it this far while it speaks. */
    public static final float VOICE_DB = 6f;

    /** What the client wants to hear: the top layer's latest track. */
    public record Wanted(MusicLayer layer, ResourceLocation track) {}

    private static final Map<MusicLayer, LinkedHashMap<String, ResourceLocation>> CLIENT = new EnumMap<>(MusicLayer.class);
    private static ResourceLocation sting;
    private static int clientFade = -1;
    private static final Map<String, Duck> DUCKS = new HashMap<>();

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

    /** One-shot music uses the existing cue channel. Older directors receive a balanced push/pop. */
    public static void sting(ServerPlayer player, ResourceLocation sound) {
        push(player, MusicLayer.SCENE, "exile_core:sting", sound);
        pop(player, MusicLayer.SCENE, "exile_core:sting");
    }

    public static ResourceLocation takeSting() {
        ResourceLocation next = sting;
        sting = null;
        return next;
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

    /**
     * Holds the player's music {@code db} down for {@code ticks} under {@code key} (a later duck under the same key
     * replaces it; 0 ticks lets it go). Holds under different keys don't add up: the deepest one counts.
     */
    public static void duck(ServerPlayer player, String key, float db, int ticks) {
        ToClient.send(player, new Duck(key, db, ticks));
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToClient(Push.TYPE, Push.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> received(msg)));
        r.playToClient(Duck.TYPE, Duck.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> clientDuck(msg.key(), msg.db(), msg.ticks())));
    }

    // ---- the client's copy, read by the director each tick (plain data: no client classes here) ----------------

    static void received(Push msg) {
        if (msg.layer() == MusicLayer.SCENE && msg.key().equals("exile_core:sting")) {
            msg.track().ifPresent(t -> sting = t);
            return;
        }
        LinkedHashMap<String, ResourceLocation> keys = CLIENT.computeIfAbsent(msg.layer(), l -> new LinkedHashMap<>());
        keys.remove(msg.key()); // a push moves to the end: the latest wins
        msg.track().ifPresent(t -> keys.put(msg.key(), t));
        if (msg.track().isEmpty() && msg.fade() >= 0) {
            clientFade = msg.fade();
        }
    }

    /** The top layer's latest track, or null when no layer holds one. */
    public static Wanted clientWanted() {
        return clientWanted(t -> true);
    }

    /** Ignore unavailable optional cues without hiding another key on this layer or a lower layer. */
    public static Wanted clientWanted(Predicate<ResourceLocation> available) {
        for (MusicLayer layer : MusicLayer.values()) {
            LinkedHashMap<String, ResourceLocation> keys = CLIENT.get(layer);
            if (keys != null && !keys.isEmpty()) {
                for (ResourceLocation track : keys.reversed().values()) {
                    if (track.equals(SILENCE) || available.test(track)) return new Wanted(layer, track);
                }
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

    /** The client's side of {@link #duck}, for client code that knows a voice is speaking (on the client thread). */
    public static void clientDuck(String key, float db, int ticks) {
        if (ticks <= 0 || db <= 0f) {
            DUCKS.remove(key);
        } else {
            DUCKS.put(key, new Duck(key, db, ticks));
        }
    }

    /** How far the music is held down this tick, in dB (the deepest hold); called once a tick, which counts them down. */
    public static float tickClientDuck() {
        float db = 0f;
        Iterator<Map.Entry<String, Duck>> it = DUCKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Duck> e = it.next();
            Duck d = e.getValue();
            db = Math.max(db, d.db());
            if (d.ticks() <= 1) {
                it.remove();
            } else {
                e.setValue(new Duck(d.key(), d.db(), d.ticks() - 1));
            }
        }
        return db;
    }

    /** Forgets every pushed track and duck (leaving a world). */
    public static void clientClear() {
        CLIENT.clear();
        sting = null;
        DUCKS.clear();
        clientFade = -1;
    }
}
