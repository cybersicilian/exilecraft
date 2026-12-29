package com.cybersicilian.exile_core.scene.client;

import com.cybersicilian.exile.rules.scene.CameraTrack;
import com.cybersicilian.exile.rules.scene.Frame;
import com.cybersicilian.exile.rules.scene.SceneTime;
import com.cybersicilian.exile.rules.scene.V3;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.killcam.client.KillCamClient;
import com.cybersicilian.exile_core.scene.SceneSpec;
import com.cybersicilian.exile_core.scene.Scenes;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Plays the scenes the server sends ({@link Scenes}): the camera follows the scene's track (through
 * {@link CameraDirector}), letterbox bars slide in, a fade to black and frost on the glass come and go, sounds and
 * names over the lower bar land on their ticks; a boss's intro card freezes the picture ({@link FreezeFrame}). While
 * it plays nothing else is on the screen ({@link Cinematics}), the player's body stays where it is and their input is
 * held; holding Sneak for a second skips their own view (and tells the server, which ends the scene once every
 * viewer has). A scene waits while the world is still loading, and takes over from a kill cam. A group scene runs on
 * the server's clock: a client that starts it late (a slow packet, a loading screen, a rejoin) joins it that far in,
 * without the one-off sounds it missed, and one that comes too late for any of it plays nothing.
 *
 * <p>Performance (Ian, 2026-12-11: "the cutscenes perform poorly"). A scene that arrives just after a level loads (the
 * first wake on joining, an arrival vista) used to start the moment the loading screen closed, while the chunk builder
 * was still meshing everything in view, so the camera swept through half-built terrain at the worst frame rate. Such
 * a scene now waits, up to {@link #READY_WAIT} ticks, until the sections at its anchor and at each camera key are
 * compiled ({@link #ready}). Scenes later in a level (boss reveals, on their music's beat) still start at once. Each
 * scene file is parsed once per text ({@link #SPECS}), and the camera's pose, with its wall test, is worked out once
 * per frame however often it is asked for ({@link #cameraPose}).
 */
public final class SceneClient {
    private static final ResourceLocation FROST = ResourceLocation.withDefaultNamespace("textures/misc/powder_snow_outline.png");
    /** The anchor's eye: where clipping is measured from, so the camera never ends up inside a wall. */
    private static final double EYE = 1.6;
    private static final int SKIP_HOLD = 20, CARD_FADE = 10;
    /** A group scene this few ticks behind the server starts from its top: the level clock is only that exact. */
    static final int IN_STEP = 3;
    /** The longest a scene waits for the terrain it looks at to be built, in ticks. */
    static final int READY_WAIT = 60;
    /** How long after a level loads a scene still waits for its terrain: later ones start at once, on their beat. */
    static final int FRESH_LEVEL = 400;
    /** Parsed scene files by their text: a replay or a short form doesn't parse again. Small, oldest out first. */
    private static final Map<String, SceneSpec> SPECS = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, SceneSpec> eldest) { return size() > 24; }
    };

    private record Playing(ResourceLocation id, SceneSpec spec, Frame frame, int entity, long start, int length,
            ClientLevel level, Set<Integer> fired) {}

    private static long clock;
    private static Scenes.Play pending;
    /** When the pending scene could first have started (loading done), or -1. */
    private static long pendingSince = -1;
    @Nullable
    private static ClientLevel lastLevel;
    private static long levelSince;
    /** This frame's camera pose, kept for the other callers in the same frame. */
    @Nullable
    private static Playing posedFor;
    private static long posedAt = Long.MIN_VALUE;
    private static float posedPartial = Float.NaN;
    @Nullable
    private static KillCamClient.Pose posed;
    private static Playing now;
    private static int sneakHeld;
    private static SceneSpec.Card card;
    private static int cardAt;
    @Nullable
    private static SoundInstance music;

    private SceneClient() {}

    public static void init() {
        Scenes.onClient(play -> {
            pending = play;
            pendingSince = -1;
        });
        Cinematics.add(SceneClient::active, SceneClient::render);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) ->
                FreezeFrame.disconnected());
        NeoForge.EVENT_BUS.addListener((ViewportEvent.ComputeFov e) -> {
            if (now == null || !e.usedConfiguredFov()) return;
            pose((float) e.getPartialTick()).ifPresent(p -> e.setFOV(e.getFOV() * p.fov()));
        });
        NeoForge.EVENT_BUS.addListener((MovementInputUpdateEvent e) -> { if (now != null) hold(e.getInput()); });
        NeoForge.EVENT_BUS.addListener((InputEvent.InteractionKeyMappingTriggered e) -> {
            if (now == null) return;
            e.setCanceled(true);
            e.setSwingHand(false);
        });
        NeoForge.EVENT_BUS.addListener((SelectMusicEvent e) -> {
            if (music != null && Minecraft.getInstance().getSoundManager().isActive(music)) e.setMusic(null);
        });
    }

    public static boolean active() { return now != null; }

    /** Viewer-local animation clock. Includes terrain waits, skips and late starts just like the camera. */
    public static double elapsedTicks(ResourceLocation scene, float partialTick) {
        return now != null && now.id().equals(scene) ? time(partialTick) : -1;
    }

    /**
     * True while a scene with its own music cue plays: the music director steps aside for it. A scene without one (a
     * boss's reveal) plays over whatever the director plays, so the boss's track runs on unbroken into the fight.
     */
    public static boolean scored() {
        Playing p = now;
        return p != null && p.spec().cues().stream().anyMatch(c -> c instanceof SceneSpec.Sound s && s.music()
                && Minecraft.getInstance().getSoundManager().getSoundEvent(s.sound()) != null);
    }

    /**
     * True while a scene's music cue of {@code track} still sounds, in the scene or after it (a cue plays on to its
     * end). The director leaves it be rather than start the same track over it: the Wake's F02 is also the Wake Hall's.
     */
    public static boolean sounding(ResourceLocation track) {
        SoundInstance m = music;
        return m != null && m.getLocation().equals(track) && Minecraft.getInstance().getSoundManager().isActive(m);
    }

    public static boolean musicPlaying() {
        return music != null && Minecraft.getInstance().getSoundManager().isActive(music);
    }

    public static void stopMusic() {
        if (music != null) Minecraft.getInstance().getSoundManager().stop(music);
        music = null;
    }

    static void tick() {
        clock++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            levelSince = clock;
        }
        if (pending != null && mc.player != null && mc.level != null && !(mc.screen instanceof ReceivingLevelScreen)) {
            if (pendingSince < 0) pendingSince = clock;
            if (clock - levelSince >= FRESH_LEVEL || clock - pendingSince >= READY_WAIT || ready(pending, mc)) {
                start(pending, mc);
                pending = null;
                pendingSince = -1;
            }
        }
        Playing p = now;
        if (p == null) return;
        int t = (int) (clock - p.start());
        for (int i = 0; i < p.spec().cues().size(); i++) {
            SceneSpec.Cue cue = p.spec().cues().get(i);
            if (cue.tick() <= t && p.fired().add(i)) fire(cue, p, mc, t);
        }
        sneakHeld = p.spec().skippable() && mc.options.keyShift.isDown() ? sneakHeld + 1 : 0;
        boolean skip = sneakHeld >= SKIP_HOLD;
        if (skip && mc.getConnection() != null && mc.getConnection().hasChannel(Scenes.Skip.TYPE)) {
            PacketDistributor.sendToServer(new Scenes.Skip(p.id()));
        }
        if (mc.player == null || !mc.player.isAlive() || mc.level != p.level() || t >= p.length() || skip) {
            if (t < p.length() && scored()) stopMusic();
            now = null;
            card = null;
            sneakHeld = 0;
            FreezeFrame.release();
        }
    }

    /** The scene file parsed, from the cache when this text was seen before; null when it doesn't parse. */
    @Nullable
    private static SceneSpec spec(Scenes.Play play) {
        SceneSpec spec = SPECS.get(play.json());
        if (spec != null) return spec;
        try {
            spec = SceneSpec.parse(JsonParser.parseString(play.json()).getAsJsonObject());
        } catch (RuntimeException ex) {
            ExileCore.LOGGER.error("Bad scene {} from the server: {}", play.id(), ex.getMessage());
            return null;
        }
        SPECS.put(play.json(), spec);
        return spec;
    }

    /** Whether the terrain the scene looks at is built: the sections at its anchor and at each of its camera keys. */
    static boolean ready(Scenes.Play play, Minecraft mc) {
        SceneSpec spec = spec(play);
        if (spec == null) return true;
        Scenes.Anchor a = play.anchor();
        Frame f = new Frame(new V3(a.x(), a.y(), a.z()), a.yaw());
        if (!built(mc, f.origin())) return false;
        for (CameraTrack.Key k : spec.track().keys()) {
            if (!k.eye() && !built(mc, f.toWorld(k.pos()))) return false;
        }
        return true;
    }

    private static boolean built(Minecraft mc, V3 at) {
        ClientLevel level = mc.level;
        if (level == null) return true;
        int y = Mth.clamp((int) Math.floor(at.y()), level.getMinBuildHeight(), level.getMaxBuildHeight() - 1);
        BlockPos p = BlockPos.containing(at.x(), y, at.z());
        if (!level.hasChunkAt(p)) return false;
        try {
            return mc.levelRenderer.isSectionCompiled(p);
        } catch (RuntimeException ex) {
            return mc.levelRenderer.hasRenderedAllSections();
        }
    }

    private static void start(Scenes.Play play, Minecraft mc) {
        SceneSpec spec = spec(play);
        if (spec == null) return;
        KillCamClient.stop();
        Scenes.Anchor a = play.anchor();
        int length = play.shortForm() && spec.seenLength() > 0 ? Math.min(spec.seenLength(), spec.length()) : spec.length();
        // A group scene keeps the server's time: how far in it already is, by the level's clock.
        long late = play.group() && mc.level != null ? mc.level.getGameTime() - play.start() : 0;
        if (late <= IN_STEP) late = 0;
        if (late >= length) return;
        spec = AmbientScenes.arrange(play.id(), spec, length, mc.getSoundManager());
        if (music != null) stopMusic();
        Set<Integer> fired = new HashSet<>();
        for (int i = 0; late > 0 && i < spec.cues().size(); i++) {
            // Joining late: the one-off sounds already past are not played in a heap; music and names still are.
            if (spec.cues().get(i) instanceof SceneSpec.Sound snd && !snd.music() && snd.tick() < late) fired.add(i);
        }
        now = new Playing(play.id(), spec, new Frame(new V3(a.x(), a.y(), a.z()), a.yaw()), a.entity(), clock - late,
                length, mc.level, fired);
        card = null;
        sneakHeld = 0;
        FreezeFrame.release();
    }

    private static void fire(SceneSpec.Cue cue, Playing p, Minecraft mc, int t) {
        switch (cue) {
            case SceneSpec.Card c -> {
                card = c;
                cardAt = c.tick(); // not the tick it fired on: a late joiner sees the name as far along as everyone

            }
            case SceneSpec.Sound s -> {
                if (mc.getSoundManager().getSoundEvent(s.sound()) == null) {
                    ExileCore.LOGGER.debug("Scene {}: no sound {} yet", p.id(), s.sound());
                    return;
                }
                if (s.music()) {
                    mc.getMusicManager().stopPlaying();
                    if (music != null) mc.getSoundManager().stop(music);
                    music = new SimpleSoundInstance(s.sound(), SoundSource.MUSIC, s.volume(), s.pitch(),
                            SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
                    mc.getSoundManager().play(music);
                } else if (s.atAnchor()) {
                    V3 o = p.frame().origin();
                    mc.getSoundManager().play(new SimpleSoundInstance(s.sound(), source(s.source()), s.volume(), s.pitch(),
                            SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR, o.x(), o.y(),
                            o.z(), false));
                } else {
                    mc.getSoundManager().play(new SimpleSoundInstance(s.sound(), source(s.source()), s.volume(), s.pitch(),
                            SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
                }
            }
            case SceneSpec.Say say -> { }       // said in the world by the server (Scenes), seen as a bubble
            case SceneSpec.Event event -> { }   // done in the world by the server
        }
    }

    private static SoundSource source(String name) {
        try {
            return SoundSource.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return SoundSource.MASTER;
        }
    }

    /** Holds the player still: no walking, jumping or sneaking moves them while the scene has the view. */
    private static void hold(Input in) {
        in.forwardImpulse = 0;
        in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = false;
        in.jumping = false;
        in.shiftKeyDown = false;
    }

    private static double time(float partialTick) {
        Playing p = now;
        return p == null ? 0 : clock - p.start() + partialTick;
    }

    private static java.util.Optional<CameraTrack.Pose> pose(float partialTick) {
        Playing p = now;
        return p == null ? java.util.Optional.empty() : p.spec().track().at(time(partialTick));
    }

    /** The scene's frame this frame: it walks with its entity, if it follows one. */
    private static Frame frame(Playing p, float partialTick) {
        if (p.entity() < 0) return p.frame();
        Entity e = p.level().getEntity(p.entity());
        if (e == null) return p.frame();
        Vec3 at = e.getPosition(partialTick);
        return p.frame().at(new V3(at.x, at.y, at.z));
    }

    /** The camera's pose this frame, or null when no scene has the view (or the player's own eyes do). */
    @Nullable
    static KillCamClient.Pose cameraPose(BlockGetter level, float partialTick) {
        Playing p = now;
        if (p == null) return null;
        if (p == posedFor && posedAt == clock && posedPartial == partialTick) return posed;
        posedFor = p;
        posedAt = clock;
        posedPartial = partialTick;
        posed = workOutPose(p, level, partialTick);
        return posed;
    }

    @Nullable
    private static KillCamClient.Pose workOutPose(Playing p, BlockGetter level, float partialTick) {
        CameraTrack.Pose pose = pose(partialTick).orElse(null);
        if (pose == null) return null;
        Frame f = frame(p, partialTick);
        V3 at = f.toWorld(pose.pos());
        V3 look = f.toWorld(pose.look());
        Vec3 wanted = new Vec3(at.x(), at.y(), at.z());
        if (p.spec().clip()) {
            V3 eye = f.toWorld(new V3(0, EYE, 0));
            Vec3 from = new Vec3(eye.x(), eye.y(), eye.z());
            BlockHitResult hit = level.clip(new ClipContext(from, wanted, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
                    CollisionContext.empty()));
            if (hit.getType() != HitResult.Type.MISS) wanted = hit.getLocation().subtract(wanted.subtract(from).normalize().scale(0.3));
        }
        double[] yp = look.sub(new V3(wanted.x, wanted.y, wanted.z)).yawPitch();
        return new KillCamClient.Pose(wanted, (float) yp[0], (float) yp[1]);
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Playing p = now;
        if (p == null) return;
        double t = time(delta.getGameTimeDeltaPartialTick(false));
        SceneSpec.Card c = card;
        boolean intro = p.spec().letterbox() && p.spec().bars() == SceneSpec.Bars.INTRO;
        FreezeFrame.hold(g, intro && c != null && IntroCard.holds(t - cardAt, c.length()));
        int w = g.guiWidth(), h = g.guiHeight();
        float frost = (float) Mth.clamp(p.spec().frost().at(t), 0, 1);
        if (frost > 0.01F) {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            g.setColor(1.0F, 1.0F, 1.0F, frost);
            g.blit(FROST, 0, 0, -90, 0.0F, 0.0F, w, h, w, h);
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
        double black = Mth.clamp(p.spec().black().at(t), 0, 1);
        if (black > 0.004) g.fill(0, 0, w, h, (int) Math.round(black * 255) << 24);
        if (!p.spec().letterbox()) return;
        int bar = Letterbox.bars(g, SceneTime.letterbox(t, p.length(), p.spec().barIn(), p.spec().barOut()),
                intro ? Letterbox.INTRO : Letterbox.THIN);
        if (bar <= 0 || c == null) return;
        double in = t - cardAt;
        if (intro) {
            IntroCard.draw(g, bar, in, c.length(), Component.translatable(c.key()),
                    c.under() == null ? null : Component.translatable(c.under()));
            return;
        }
        double fade = Mth.clamp(Math.min(in, c.length() - in) / CARD_FADE, 0.0, 1.0);
        Letterbox.caption(g, bar, fade, null, Component.translatable(c.key()),
                c.under() == null ? null : Component.translatable(c.under()).withStyle(ChatFormatting.ITALIC));
    }
}
