package com.cybersicilian.exile_core.scene.client;

import com.cybersicilian.exile.rules.scene.CameraTrack;
import com.cybersicilian.exile.rules.scene.Frame;
import com.cybersicilian.exile.rules.scene.SceneTime;
import com.cybersicilian.exile.rules.scene.V3;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.killcam.client.KillCamClient;
import com.cybersicilian.exile_core.progress.client.ActCardClient;
import com.cybersicilian.exile_core.scene.SceneSpec;
import com.cybersicilian.exile_core.scene.Scenes;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Plays the scenes the server sends ({@link Scenes}): the camera follows the scene's track (through
 * {@link CameraDirector}), letterbox bars slide in, a fade to black and frost on the glass come and go, sounds and
 * names in the letterbox land on their ticks. While it plays the player's body stays where it is and their input is
 * held; holding Sneak for a second skips their own view. A scene waits while the world is still loading, and takes
 * over from a kill cam.
 */
public final class SceneClient {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "scene");
    private static final ResourceLocation FROST = ResourceLocation.withDefaultNamespace("textures/misc/powder_snow_outline.png");
    /** The anchor's eye: where clipping is measured from, so the camera never ends up inside a wall. */
    private static final double EYE = 1.6;
    private static final int SKIP_HOLD = 20, CARD_FADE = 10;

    private record Playing(ResourceLocation id, SceneSpec spec, Frame frame, int entity, long start, int length,
            ClientLevel level, Set<Integer> fired) {}

    private static long clock;
    private static Scenes.Play pending;
    private static Playing now;
    private static int sneakHeld;
    private static SceneSpec.Card card;
    private static int cardAt;
    @Nullable
    private static SoundInstance music;

    private SceneClient() {}

    public static void init(IEventBus modBus) {
        Scenes.onClient(play -> pending = play);
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, SceneClient::render));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener((RenderHandEvent e) -> { if (now != null) e.setCanceled(true); });
        NeoForge.EVENT_BUS.addListener((RenderHighlightEvent.Block e) -> { if (now != null) e.setCanceled(true); });
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> {
            if (now == null) return;
            ResourceLocation n = e.getName();
            if (!n.equals(LAYER) && !n.equals(VanillaGuiLayers.CHAT) && !n.equals(ActCardClient.LAYER)) e.setCanceled(true);
        });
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

    static void tick() {
        clock++;
        Minecraft mc = Minecraft.getInstance();
        if (pending != null && mc.player != null && mc.level != null && !(mc.screen instanceof ReceivingLevelScreen)) {
            start(pending, mc);
            pending = null;
        }
        Playing p = now;
        if (p == null) return;
        int t = (int) (clock - p.start());
        for (int i = 0; i < p.spec().cues().size(); i++) {
            SceneSpec.Cue cue = p.spec().cues().get(i);
            if (cue.tick() <= t && p.fired().add(i)) fire(cue, p, mc, t);
        }
        sneakHeld = p.spec().skippable() && mc.options.keyShift.isDown() ? sneakHeld + 1 : 0;
        if (mc.player == null || !mc.player.isAlive() || mc.level != p.level() || t >= p.length()
                || sneakHeld >= SKIP_HOLD) {
            now = null;
            card = null;
            sneakHeld = 0;
        }
    }

    private static void start(Scenes.Play play, Minecraft mc) {
        SceneSpec spec;
        try {
            spec = SceneSpec.parse(JsonParser.parseString(play.json()).getAsJsonObject());
        } catch (RuntimeException ex) {
            ExileCore.LOGGER.error("Bad scene {} from the server: {}", play.id(), ex.getMessage());
            return;
        }
        KillCamClient.stop();
        Scenes.Anchor a = play.anchor();
        int length = play.shortForm() && spec.seenLength() > 0 ? Math.min(spec.seenLength(), spec.length()) : spec.length();
        now = new Playing(play.id(), spec, new Frame(new V3(a.x(), a.y(), a.z()), a.yaw()), a.entity(), clock, length,
                mc.level, new HashSet<>());
        card = null;
        sneakHeld = 0;
    }

    private static void fire(SceneSpec.Cue cue, Playing p, Minecraft mc, int t) {
        switch (cue) {
            case SceneSpec.Card c -> {
                card = c;
                cardAt = t;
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
        Minecraft mc = Minecraft.getInstance();
        if (p == null || mc.options.hideGui) return;
        double t = time(delta.getGameTimeDeltaPartialTick(false));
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
        int bar = (int) Math.round(h * 0.11 * SceneTime.letterbox(t, p.length(), p.spec().barIn(), p.spec().barOut()));
        if (bar <= 0) return;
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        SceneSpec.Card c = card;
        if (c == null) return;
        double in = t - cardAt;
        double fade = Mth.clamp(Math.min(in, c.length() - in) / CARD_FADE, 0.0, 1.0);
        int alpha = (int) (255 * fade) << 24;
        if ((alpha >>> 24) < 8) return;
        g.pose().pushPose();
        g.pose().translate(w / 2.0F, h - bar + (bar - mc.font.lineHeight * 1.5F) / 2.0F, 0);
        g.pose().scale(1.5F, 1.5F, 1.0F);
        g.drawCenteredString(mc.font, Component.translatable(c.key()), 0, 0, 0xFFD27A | alpha);
        g.pose().popPose();
    }
}
