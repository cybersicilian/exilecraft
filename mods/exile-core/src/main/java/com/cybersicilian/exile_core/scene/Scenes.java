package com.cybersicilian.exile_core.scene;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.killcam.KillCams;
import com.cybersicilian.exile_core.net.ToClient;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Scenes (Exile Core, #1255): short, data-driven cutscenes the server starts and each watching client plays
 * ({@code scene/client/SceneClient}). The rules ({@code docs/score-and-scenes.md}):
 * <ul>
 *   <li>Never while anyone can be hurt. {@link #playWhenSafe} waits until no mob hunts the player, they stand on the
 *       ground with nothing open (and under the sky, if the scene asks), then plays; after a minute it gives up.</li>
 *   <li>Everyone watching is held as a group until the longest view ends, even one who skipped or saw the short
 *       form: they take no damage and no mob takes them as a new target. A caller that paused a fight gets
 *       {@code onEnd} when that longest view ends.</li>
 *   <li>Lines said ({@code "say"}) and world events ({@code "event"}, handled by whoever registered them with
 *       {@link #on}) happen on the server at their tick, once per playing, for everyone near.</li>
 *   <li>A seen scene can be watched again from the Ledger's Library ({@link #replay}): whole, through the safe
 *       wait, without its lines or events happening again.</li>
 *   <li>A scene a player has seen plays its short form, or not at all ({@code "seen"} in the file). What each
 *       player has seen is kept on them through death.</li>
 * </ul>
 * Everything here is general: callers name a scene, an anchor and who watches.
 */
public final class Scenes {
    /** Where a scene stands: a point and a facing, optionally following an entity (its id, else -1). */
    public record Anchor(double x, double y, double z, float yaw, int entity) {
        public static Anchor of(Entity e) { return new Anchor(e.getX(), e.getY(), e.getZ(), e.getYRot(), -1); }

        public static Anchor at(Vec3 at, float yaw) { return new Anchor(at.x, at.y, at.z, yaw, -1); }

        public Anchor following(Entity e) { return new Anchor(x, y, z, yaw, e.getId()); }
    }

    /** Server to client: play this scene. {@code json} is the scene file; {@code shortForm} plays only its seen length. */
    public record Play(ResourceLocation id, String json, Anchor anchor, boolean shortForm) implements CustomPacketPayload {
        public static final Type<Play> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "scene_play"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Play> CODEC = StreamCodec.of(Play::write, Play::read);

        private static void write(RegistryFriendlyByteBuf buf, Play p) {
            buf.writeResourceLocation(p.id);
            buf.writeUtf(p.json, 262_144);
            buf.writeDouble(p.anchor.x());
            buf.writeDouble(p.anchor.y());
            buf.writeDouble(p.anchor.z());
            buf.writeFloat(p.anchor.yaw());
            buf.writeVarInt(p.anchor.entity());
            buf.writeBoolean(p.shortForm);
        }

        private static Play read(RegistryFriendlyByteBuf buf) {
            return new Play(buf.readResourceLocation(), buf.readUtf(262_144),
                    new Anchor(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readVarInt()),
                    buf.readBoolean());
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    /** The scenes a player has seen, by id. Kept through death. */
    static final Supplier<AttachmentType<List<String>>> SEEN = ATTACHMENTS.register("scenes_seen",
            () -> AttachmentType.<List<String>>builder(() -> List.of()).serialize(Codec.STRING.listOf()).copyOnDeath().build());

    /**
     * What a scene's {@code "event"} cue does in the world, registered by the mod that owns it ({@link #on}).
     * {@code at} is the entity the anchor follows, if it still stands; {@code audience} are those watching.
     */
    @FunctionalInterface
    public interface SceneEvent {
        void fire(ServerLevel level, Anchor anchor, @Nullable Entity at, List<ServerPlayer> audience);
    }

    /** A minute: how long {@link #playWhenSafe} waits for a safe moment. */
    static final int SAFE_WAIT = 1200;
    /** A player this few ticks into their body (a login, a respawn) is held {@link #LOAD_GRACE} longer by a scene. */
    static final int JUST_ARRIVED = 200, LOAD_GRACE = 100;

    private record Waiting(ResourceLocation id, Function<ServerPlayer, Anchor> anchor,
            BiConsumer<ServerPlayer, Boolean> started, @Nullable Consumer<ServerPlayer> onEnd, long until,
            boolean replay) {}

    private static final Map<UUID, Long> HELD = new HashMap<>();
    private static final Map<UUID, List<Waiting>> WAITING = new HashMap<>();
    /** What runs at a server tick: scene endings and the world cues of scenes playing. */
    private static final List<Map.Entry<Long, Runnable>> TIMELINE = new ArrayList<>();
    private static final Map<ResourceLocation, SceneEvent> EVENTS = new ConcurrentHashMap<>();
    /** Set by the client at setup; does nothing on a dedicated server. */
    private static Consumer<Play> onClient = p -> {};

    private Scenes() {}

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToClient(Play.TYPE, Play.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onClient.accept(msg))));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(SceneTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener(Scenes::incoming);
        NeoForge.EVENT_BUS.addListener(Scenes::target);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            HELD.remove(e.getEntity().getUUID());
            WAITING.remove(e.getEntity().getUUID());
            FirstSight.forget(e.getEntity().getUUID());
        });
        SceneCommands.init();
    }

    /** The client's handler for scenes sent to it. */
    public static void onClient(Consumer<Play> handler) { onClient = handler; }

    public static boolean exists(ResourceLocation id) { return SceneTable.INSTANCE.get(id) != null; }

    /** Registers what a scene's {@code {"event": "<id>"}} cue does. One handler per id; a later one replaces it. */
    public static void on(ResourceLocation event, SceneEvent handler) { EVENTS.put(event, handler); }

    /**
     * Plays a scene now to everyone in {@code audience} and holds them for it. Returns how many ticks the longest
     * view lasts (0 when nobody watches: an unknown scene, or everyone has seen one that has no short form).
     * {@code onEnd}, if given, runs on the server thread when that view ends (next tick when it is 0).
     */
    public static int play(ResourceLocation id, Anchor anchor, Collection<ServerPlayer> audience, @Nullable Runnable onEnd) {
        return play(id, anchor, audience, onEnd, false);
    }

    /** {@code replay}: everyone sees it whole, and its lines and world events do not happen again. */
    private static int play(ResourceLocation id, Anchor anchor, Collection<ServerPlayer> audience, @Nullable Runnable onEnd,
            boolean replay) {
        SceneTable.Entry entry = SceneTable.INSTANCE.get(id);
        int longest = 0;
        long now = -1;
        List<ServerPlayer> watching = new ArrayList<>();
        for (ServerPlayer p : audience) {
            if (entry == null) break;
            now = p.getServer().getTickCount();
            int len = replay ? entry.spec().length() : viewLength(p, id, entry.spec());
            if (len <= 0) continue;
            boolean shortForm = len < entry.spec().length();
            if (!ToClient.send(p, new Play(id, entry.json(), anchor, shortForm))) continue;
            markSeen(p, id);
            watching.add(p);
            longest = Math.max(longest, len);
        }
        // The audience resumes as a group, not when an individual's short form ends or their view is skipped.
        // This also protects audience members whose seen form has no view at all.
        if (longest > 0) {
            long until = now + longest;
            // A player who has only just come into the world is still loading it, and their client holds the scene
            // back until the terrain in view is built (SceneClient.ready): hold them that much longer.
            for (ServerPlayer p : audience) {
                HELD.merge(p.getUUID(), p.tickCount < JUST_ARRIVED ? until + LOAD_GRACE : until, Math::max);
            }
            if (!replay) world(entry.spec(), anchor, watching, now, longest);
        }
        if (onEnd != null) at(Math.max(now, 0) + longest, onEnd);
        return longest;
    }

    /**
     * Plays a scene this player has seen again, whole, where they stand, once it is safe ({@link #safe}); for the
     * Ledger Library's "Watch again". Their seen record stays. False when they haven't seen it or it is gone.
     */
    public static boolean replay(ServerPlayer player, @Nullable ResourceLocation id) {
        if (id == null || !exists(id) || !seen(player, id)) return false;
        List<Waiting> queue = WAITING.computeIfAbsent(player.getUUID(), u -> new ArrayList<>());
        if (queue.stream().anyMatch(w -> w.replay() && w.id().equals(id))) return true;
        queue.add(new Waiting(id, Anchor::of, (p, played) -> {}, null, player.getServer().getTickCount() + SAFE_WAIT, true));
        return true;
    }

    /** The scenes this player has seen, with the lang key that names each (its first card), or "" when it has none. */
    public static List<Map.Entry<ResourceLocation, String>> seenScenes(ServerPlayer player) {
        List<Map.Entry<ResourceLocation, String>> out = new ArrayList<>();
        for (String s : player.getData(SEEN)) {
            ResourceLocation id = ResourceLocation.tryParse(s);
            SceneTable.Entry entry = id == null ? null : SceneTable.INSTANCE.get(id);
            if (entry == null) continue;
            String title = entry.spec().cues().stream().filter(c -> c instanceof SceneSpec.Card)
                    .map(c -> ((SceneSpec.Card) c).key()).findFirst().orElse("");
            out.add(Map.entry(id, title));
        }
        return out;
    }

    private static void at(long tick, Runnable run) { TIMELINE.add(Map.entry(tick, run)); }

    /** Schedules the scene's world cues (lines said, events) inside the longest view. */
    private static void world(SceneSpec spec, Anchor anchor, List<ServerPlayer> watching, long now, int longest) {
        ServerLevel level = watching.get(0).serverLevel();
        List<ServerPlayer> audience = List.copyOf(watching);
        for (SceneSpec.Cue cue : spec.cues()) {
            if (cue.world() && cue.tick() < longest) at(now + cue.tick(), () -> fire(cue, level, anchor, audience));
        }
    }

    private static void fire(SceneSpec.Cue cue, ServerLevel level, Anchor anchor, List<ServerPlayer> audience) {
        Entity at = anchor.entity() < 0 ? null : level.getEntity(anchor.entity());
        if (at != null && !at.isAlive()) at = null;
        switch (cue) {
            case SceneSpec.Say say -> {
                // Speech is a world bubble over the speaker, never letterbox text; a scene with no speaker says nothing.
                if (at != null) com.cybersicilian.exile_core.cue.Cue.say(at, Component.translatable(say.key()));
            }
            case SceneSpec.Event event -> {
                SceneEvent handler = EVENTS.get(event.id());
                if (handler == null) ExileCore.LOGGER.warn("Scene event {} has no handler", event.id());
                else handler.fire(level, anchor, at, audience.stream().filter(p -> !p.hasDisconnected()).toList());
            }
            default -> { }
        }
    }

    /**
     * Plays a scene to one player when it is safe to take their view ({@link #safe}), anchored where
     * {@code anchor} says at that moment. {@code started} runs with the player and true when it plays, or false
     * when the scene is unknown, already seen with no short form, or no safe moment came within a minute.
     */
    public static void playWhenSafe(ServerPlayer player, ResourceLocation id, Function<ServerPlayer, Anchor> anchor,
            BiConsumer<ServerPlayer, Boolean> started) {
        playWhenSafe(player, id, anchor, started, null);
    }

    /** {@link #playWhenSafe}, with {@code onEnd} run for the player when their view of the scene ends. */
    public static void playWhenSafe(ServerPlayer player, ResourceLocation id, Function<ServerPlayer, Anchor> anchor,
            BiConsumer<ServerPlayer, Boolean> started, @Nullable Consumer<ServerPlayer> onEnd) {
        SceneTable.Entry entry = SceneTable.INSTANCE.get(id);
        if (entry == null || viewLength(player, id, entry.spec()) <= 0) {
            started.accept(player, false);
            return;
        }
        long until = player.getServer().getTickCount() + SAFE_WAIT;
        WAITING.computeIfAbsent(player.getUUID(), u -> new ArrayList<>())
                .add(new Waiting(id, anchor, started, onEnd, until, false));
    }

    /** True while a scene holds this player (no damage, no new hunters). */
    public static boolean held(Player player) {
        Long until = HELD.get(player.getUUID());
        return until != null && player.getServer() != null && player.getServer().getTickCount() < until;
    }

    /** Whether the view can be taken now: alive, on the ground, nothing open, nothing hunting, not held already. */
    public static boolean safe(ServerPlayer p, boolean needsSky) {
        if (!p.isAlive() || p.isSpectator() || p.isSleeping() || !p.onGround() || held(p)) return false;
        if (p.containerMenu != p.inventoryMenu || KillCams.hunted(p)) return false;
        return !needsSky || p.level().canSeeSky(p.blockPosition().above());
    }

    /** How long this player's view of a scene lasts: whole, short, or 0 when seen and it has no short form. */
    static int viewLength(ServerPlayer p, ResourceLocation id, SceneSpec spec) {
        if (spec.seenLength() == SceneSpec.ALWAYS_WHOLE || !seen(p, id)) return spec.length();
        return Math.min(spec.seenLength(), spec.length());
    }

    /** Whether this player has seen the scene (it is kept on them through death). */
    public static boolean seen(ServerPlayer p, ResourceLocation id) { return p.getData(SEEN).contains(id.toString()); }

    static void markSeen(ServerPlayer p, ResourceLocation id) {
        List<String> seen = p.getData(SEEN);
        if (seen.contains(id.toString())) return;
        List<String> more = new ArrayList<>(seen);
        more.add(id.toString());
        p.setData(SEEN, List.copyOf(more));
    }

    static void forget(ServerPlayer p) { p.setData(SEEN, List.of()); }

    static void forgetOne(ServerPlayer p, ResourceLocation id) {
        List<String> seen = p.getData(SEEN);
        if (seen.contains(id.toString())) p.setData(SEEN, seen.stream().filter(s -> !s.equals(id.toString())).toList());
    }

    static java.util.Set<ResourceLocation> ids() { return SceneTable.INSTANCE.ids(); }

    private static void incoming(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && held(p)) e.setCanceled(true);
    }

    private static void target(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && held(p)) e.setCanceled(true);
    }

    private static void tick(MinecraftServer server) {
        long now = server.getTickCount();
        HELD.values().removeIf(until -> until <= now);
        List<Runnable> due = new ArrayList<>();
        for (Iterator<Map.Entry<Long, Runnable>> it = TIMELINE.iterator(); it.hasNext(); ) {
            Map.Entry<Long, Runnable> next = it.next();
            if (next.getKey() > now) continue;
            it.remove();
            due.add(next.getValue());
        }
        // Run after the walk: an ending may start another scene, which adds to the timeline.
        due.forEach(Runnable::run);
        if (now % 10 != 0 || WAITING.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, List<Waiting>>> it = WAITING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, List<Waiting>> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || e.getValue().isEmpty()) {
                it.remove();
                continue;
            }
            Waiting w = e.getValue().get(0);
            SceneTable.Entry entry = SceneTable.INSTANCE.get(w.id());
            if (entry == null || now >= w.until()) {
                e.getValue().remove(0);
                w.started().accept(p, false);
            } else if (safe(p, entry.spec().needsSky())) {
                e.getValue().remove(0);
                Consumer<ServerPlayer> onEnd = w.onEnd();
                boolean played = play(w.id(), w.anchor().apply(p), List.of(p),
                        onEnd == null ? null : () -> onEnd.accept(p), w.replay()) > 0;
                w.started().accept(p, played);
            }
        }
    }
}
