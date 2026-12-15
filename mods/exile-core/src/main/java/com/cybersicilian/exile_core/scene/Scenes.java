package com.cybersicilian.exile_core.scene;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.killcam.KillCams;
import com.cybersicilian.exile_core.net.ToClient;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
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
 *   <li>Who watches is in the scene's file ({@code "audience"}: the one player, everyone within a radius of the
 *       anchor, or everyone in the arena the caller bounds); {@link #play(ResourceLocation, Anchor, ServerLevel,
 *       ServerPlayer, Predicate, Runnable)} reads it. A caller that already knows its players passes them.</li>
 *   <li>Everyone watching is held as a group until the longest view ends, even one who skipped or saw the short
 *       form: they take no damage and no mob takes them as a new target. A caller that paused a fight gets
 *       {@code onEnd} when that longest view ends. When every viewer still here has skipped ({@link #skipped}), the
 *       scene ends there: its remaining world events happen at once, its remaining lines are dropped.</li>
 *   <li>The scene runs on the server's clock. The play packet carries the level time of the scene's first tick, so a
 *       group scene's late viewer (a slow packet, a loading screen, a rejoin) joins it where it is, in step with
 *       the lines and events in the world, and a viewer who logs back in mid-scene is sent it again.</li>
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

    /**
     * Server to client: play this scene. {@code json} is the scene file; {@code shortForm} plays only its seen length.
     * {@code start} is the level's game time at the scene's first tick; when {@code group}, a client that starts late
     * joins the scene that far in rather than from its top, so everyone's view and the world's cues stay in step.
     */
    public record Play(ResourceLocation id, String json, Anchor anchor, boolean shortForm, long start, boolean group)
            implements CustomPacketPayload {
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
            buf.writeVarLong(p.start);
            buf.writeBoolean(p.group);
        }

        private static Play read(RegistryFriendlyByteBuf buf) {
            return new Play(buf.readResourceLocation(), buf.readUtf(262_144),
                    new Anchor(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readVarInt()),
                    buf.readBoolean(), buf.readVarLong(), buf.readBoolean());
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: this player held Sneak and skipped their view of the scene. */
    public record Skip(ResourceLocation id) implements CustomPacketPayload {
        public static final Type<Skip> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "scene_skip"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Skip> CODEC =
                StreamCodec.of((buf, s) -> buf.writeResourceLocation(s.id), buf -> new Skip(buf.readResourceLocation()));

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

    /**
     * One playing of a scene: who watches and for how long, who is held and until when, the world cues still to
     * come, and what runs at its end. Times are server ticks; {@code startGame} is the level's time at its tick 0.
     */
    private static final class Session {
        final ResourceLocation id;
        final SceneTable.Entry entry;
        final Anchor anchor;
        final ServerLevel level;
        final long start, startGame;
        final boolean group, replay;
        final Map<UUID, Integer> views = new HashMap<>();
        final Map<UUID, Long> held = new HashMap<>();
        final Set<UUID> skipped = new HashSet<>();
        final Set<UUID> away = new HashSet<>();
        final List<SceneSpec.Cue> cues = new ArrayList<>();
        @Nullable final Runnable onEnd;
        long end;
        int nextCue;

        Session(ResourceLocation id, SceneTable.Entry entry, Anchor anchor, ServerLevel level, long start, boolean group,
                boolean replay, @Nullable Runnable onEnd) {
            this.id = id;
            this.entry = entry;
            this.anchor = anchor;
            this.level = level;
            this.start = start;
            this.startGame = level.getGameTime();
            this.group = group;
            this.replay = replay;
            this.onEnd = onEnd;
        }

        List<ServerPlayer> watching() {
            List<ServerPlayer> out = new ArrayList<>();
            for (UUID u : views.keySet()) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
                if (p != null && !p.hasDisconnected()) out.add(p);
            }
            return out;
        }
    }

    private static final Map<UUID, Long> HELD = new HashMap<>();
    private static final Map<UUID, List<Waiting>> WAITING = new HashMap<>();
    /** The scenes playing now. */
    private static final List<Session> SESSIONS = new ArrayList<>();
    /** What else runs at a server tick: the ending of a scene nobody watched. */
    private static final List<Map.Entry<Long, Runnable>> TIMELINE = new ArrayList<>();
    private static final Map<ResourceLocation, SceneEvent> EVENTS = new ConcurrentHashMap<>();
    /** Set by the client at setup; does nothing on a dedicated server. */
    private static Consumer<Play> onClient = p -> {};

    private Scenes() {}

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("2").optional()
                .playToClient(Play.TYPE, Play.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onClient.accept(msg)))
                .playToServer(Skip.TYPE, Skip.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) skipped(p, msg.id());
                })));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(SceneTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener(Scenes::incoming);
        NeoForge.EVENT_BUS.addListener(Scenes::target);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            UUID who = e.getEntity().getUUID();
            HELD.remove(who);
            WAITING.remove(who);
            FirstSight.forget(who);
            for (Session s : List.copyOf(SESSIONS)) {
                if (!s.views.containsKey(who)) continue;
                s.away.add(who);
                endIfAllSkipped(s);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) rejoin(p);
        });
        SceneCommands.init();
    }

    /** The client's handler for scenes sent to it. */
    public static void onClient(Consumer<Play> handler) { onClient = handler; }

    public static boolean exists(ResourceLocation id) { return SceneTable.INSTANCE.get(id) != null; }

    /** True when the scene's file names an audience wider than one player (a radius, an arena). */
    public static boolean groupScene(ResourceLocation id) {
        SceneTable.Entry entry = SceneTable.INSTANCE.get(id);
        return entry != null && entry.spec().audience().kind() != SceneSpec.Audience.Kind.SELF;
    }

    /** Registers what a scene's {@code {"event": "<id>"}} cue does. One handler per id; a later one replaces it. */
    public static void on(ResourceLocation event, SceneEvent handler) { EVENTS.put(event, handler); }

    /**
     * Who a scene plays to, as its file says ({@code "audience"}): {@code self} alone; everyone alive and not
     * spectating within its radius of the anchor; or everyone {@code arena} accepts (the caller's boundary: a boss's
     * room, a town's walls), and failing a boundary everyone within the file's arena radius (64 blocks unless it
     * says otherwise). {@code self}, if given, always watches. Empty for an unknown scene.
     */
    public static List<ServerPlayer> audience(ResourceLocation id, ServerLevel level, Anchor anchor,
            @Nullable ServerPlayer self, @Nullable Predicate<ServerPlayer> arena) {
        SceneTable.Entry entry = SceneTable.INSTANCE.get(id);
        if (entry == null) return List.of();
        SceneSpec.Audience who = entry.spec().audience();
        List<ServerPlayer> out = new ArrayList<>();
        if (self != null) out.add(self);
        if (who.kind() == SceneSpec.Audience.Kind.SELF) return out;
        double r = who.kind() == SceneSpec.Audience.Kind.RADIUS || arena == null ? who.radius() : -1;
        for (ServerPlayer p : level.players()) {
            if (p == self || !p.isAlive() || p.isSpectator()) continue;
            if (r >= 0 ? p.distanceToSqr(anchor.x(), anchor.y(), anchor.z()) <= r * r : arena.test(p)) out.add(p);
        }
        return out;
    }

    /**
     * Plays a scene now to the audience its file names ({@link #audience}) and holds them for it. {@code self} is
     * the player it is about, if there is one; {@code arena} bounds an arena scene. Returns as the other
     * {@code play} does.
     */
    public static int play(ResourceLocation id, Anchor anchor, ServerLevel level, @Nullable ServerPlayer self,
            @Nullable Predicate<ServerPlayer> arena, @Nullable Runnable onEnd) {
        return play(id, anchor, audience(id, level, anchor, self, arena), onEnd, false);
    }

    /**
     * Plays a scene now to everyone in {@code audience} and holds them for it. Returns how many ticks the longest
     * view lasts (0 when nobody watches: an unknown scene, or everyone has seen one that has no short form).
     * {@code onEnd}, if given, runs on the server thread when that view ends (next tick when it is 0), or sooner
     * when every viewer has skipped.
     */
    public static int play(ResourceLocation id, Anchor anchor, Collection<ServerPlayer> audience, @Nullable Runnable onEnd) {
        return play(id, anchor, audience, onEnd, false);
    }

    /** {@code replay}: everyone sees it whole, and its lines and world events do not happen again. */
    private static int play(ResourceLocation id, Anchor anchor, Collection<ServerPlayer> audience, @Nullable Runnable onEnd,
            boolean replay) {
        SceneTable.Entry entry = SceneTable.INSTANCE.get(id);
        if (entry == null || audience.isEmpty()) {
            if (onEnd != null) at(nextTick(audience), onEnd);
            return 0;
        }
        ServerPlayer first = audience.iterator().next();
        long now = first.getServer().getTickCount();
        boolean group = audience.size() > 1 || entry.spec().audience().kind() != SceneSpec.Audience.Kind.SELF;
        Session s = new Session(id, entry, anchor, first.serverLevel(), now, group, replay, onEnd);
        int longest = 0;
        for (ServerPlayer p : audience) {
            int len = replay ? entry.spec().length() : viewLength(p, id, entry.spec());
            if (len <= 0) continue;
            if (!send(p, s, len)) continue;
            markSeen(p, id);
            s.views.put(p.getUUID(), len);
            longest = Math.max(longest, len);
        }
        if (longest <= 0) {
            if (onEnd != null) at(now, onEnd);
            return 0;
        }
        s.end = now + longest;
        // The audience resumes as a group, not when an individual's short form ends or their view is skipped.
        // This also protects audience members whose seen form has no view at all.
        // A player who has only just come into the world is still loading it, and their client holds the scene
        // back until the terrain in view is built (SceneClient.ready): hold them that much longer.
        for (ServerPlayer p : audience) {
            long until = p.tickCount < JUST_ARRIVED ? s.end + LOAD_GRACE : s.end;
            s.held.put(p.getUUID(), until);
            HELD.merge(p.getUUID(), until, Math::max);
        }
        if (!replay) {
            for (SceneSpec.Cue cue : entry.spec().cues()) {
                if (cue.world() && cue.tick() < longest) s.cues.add(cue);
            }
            s.cues.sort(Comparator.comparingInt(SceneSpec.Cue::tick));
        }
        SESSIONS.add(s);
        return longest;
    }

    private static long nextTick(Collection<ServerPlayer> audience) {
        for (ServerPlayer p : audience) return p.getServer().getTickCount();
        return 0; // nobody to ask: any tick is due
    }

    private static boolean send(ServerPlayer p, Session s, int viewLength) {
        return ToClient.send(p, new Play(s.id, s.entry.json(), s.anchor, viewLength < s.entry.spec().length(),
                s.startGame, s.group));
    }

    /**
     * A viewer skipped their own view (they held Sneak; the client says so). The group stays held while anyone still
     * watches. Once every viewer still here has skipped, the scene ends there: the world events it had left happen
     * at once and in order (a boss's fight must still start), the lines it had left are not said, the holds lift and
     * {@code onEnd} runs. Does nothing for a scene that cannot be skipped or that the player isn't watching.
     */
    public static void skipped(ServerPlayer player, ResourceLocation id) {
        for (Session s : List.copyOf(SESSIONS)) {
            if (!s.id.equals(id) || !s.entry.spec().skippable() || !s.views.containsKey(player.getUUID())) continue;
            s.skipped.add(player.getUUID());
            endIfAllSkipped(s);
        }
    }

    private static void endIfAllSkipped(Session s) {
        if (!SESSIONS.contains(s) || s.skipped.isEmpty()) return;
        for (UUID u : s.views.keySet()) {
            if (!s.skipped.contains(u) && !s.away.contains(u)) return;
        }
        List<ServerPlayer> audience = s.watching();
        for (; s.nextCue < s.cues.size(); s.nextCue++) {
            if (s.cues.get(s.nextCue) instanceof SceneSpec.Event) fire(s.cues.get(s.nextCue), s.level, s.anchor, audience);
        }
        finish(s);
    }

    /** Ends a playing: lifts the holds it put on (not a longer one another scene holds) and runs its ending. */
    private static void finish(Session s) {
        if (!SESSIONS.remove(s)) return;
        long now = s.level.getServer().getTickCount();
        if (now < s.end) s.held.forEach(HELD::remove); // ended early: remove(key, value) leaves a longer hold alone
        if (s.onEnd != null) s.onEnd.run();
    }

    /** A viewer who logs back in while their scene still plays is held again and sent it, to join where it is. */
    private static void rejoin(ServerPlayer p) {
        long now = p.getServer().getTickCount();
        for (Session s : SESSIONS) {
            Integer view = s.views.get(p.getUUID());
            if (view == null || !s.away.remove(p.getUUID()) || p.serverLevel() != s.level) continue;
            Long until = s.held.get(p.getUUID());
            if (until != null && until > now) HELD.merge(p.getUUID(), until, Math::max);
            if (s.start + view > now && !s.skipped.contains(p.getUUID())) {
                ToClient.send(p, new Play(s.id, s.entry.json(), s.anchor, view < s.entry.spec().length(), s.startGame, true));
            }
        }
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
                else handler.fire(level, anchor, at, audience);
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
        // A copy: a world event or an ending may start another scene.
        for (Session s : List.copyOf(SESSIONS)) {
            if (!SESSIONS.contains(s)) continue;
            List<ServerPlayer> audience = null;
            while (s.nextCue < s.cues.size() && s.start + s.cues.get(s.nextCue).tick() <= now) {
                if (audience == null) audience = s.watching();
                fire(s.cues.get(s.nextCue++), s.level, s.anchor, audience);
            }
            if (now >= s.end) finish(s);
        }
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
