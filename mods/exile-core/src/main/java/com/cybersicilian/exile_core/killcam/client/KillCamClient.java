package com.cybersicilian.exile_core.killcam.client;

import com.cybersicilian.exile.rules.killcam.KillShot;
import com.cybersicilian.exile.rules.killcam.KillShot.Feat;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.killcam.KillCams;
import com.cybersicilian.exile_core.killcam.KillCams.Shot;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The kill cam: for a couple of seconds after a kill shot ({@link KillCams}) the view cuts to a slow orbit around
 * the victim, the player's own body in shot, with letterbox bars and the shot's name ("Long shot · 62 m"). It is
 * a view only: the player keeps their body, the world keeps running, and the cam ends at once if they are hit or
 * press any key they weren't already holding. Shown every so often ({@link KillShot#due}): bosses always, anything
 * else once the player's cooldown ({@code exile_core-killcam.toml}) has passed. The camera itself is placed by
 * {@code mixin/KillCamCameraMixin}.
 */
public final class KillCamClient {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "kill_cam");
    /** Radians the orbit turns over one cam. */
    private static final double SWEEP = 0.9;
    private static final int FADE_TICKS = 6;

    /** Where the camera is this frame. */
    public record Pose(Vec3 at, float yaw, float pitch) {}

    private record Cam(Shot shot, Vec3 anchor, double radius, double startAngle, long start, int ticks,
            boolean[] held, ClientLevel level) {}

    private static long clock;
    private static long lastShown = -1;
    private static Cam cam;
    private static int lastHurtTime;

    private KillCamClient() {}

    public static void init(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, KillCamConfig.SPEC, "exile_core-killcam.toml");
        KillCams.onClient(KillCamClient::receive);
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, KillCamClient::render));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener((RenderHandEvent e) -> { if (cam != null) e.setCanceled(true); });
        NeoForge.EVENT_BUS.addListener((RenderHighlightEvent.Block e) -> { if (cam != null) e.setCanceled(true); });
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> {
            if (cam != null && !e.getName().equals(LAYER) && !e.getName().equals(VanillaGuiLayers.CHAT)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ViewportEvent.ComputeFov e) -> {
            if (cam != null && e.usedConfiguredFov()) e.setFOV(e.getFOV() * (1.0 - 0.18 * ease(progress(e.getPartialTick()))));
        });
    }

    public static boolean active() { return cam != null; }

    /** Ends the cam at once (a scene is taking the view). */
    public static void stop() { cam = null; }

    static void receive(Shot shot) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if ((!KillCamConfig.enabled() && !shot.preview()) || player == null || mc.level == null) return;
        if (com.cybersicilian.exile_core.scene.client.SceneClient.active()) return;   // a scene has the view
        if (cam != null) {
            if (shot.score() > cam.shot().score()) cam = new Cam(shot, cam.anchor(), cam.radius(), cam.startAngle(),
                    cam.start(), cam.ticks(), cam.held(), cam.level());
            return;
        }
        if (mc.screen != null) return;
        if (!shot.preview() && !KillShot.due(shot.verdict(), clock, lastShown, KillCamConfig.cooldownTicks())) return;
        Vec3 anchor = shot.at().add(0, shot.height() * 0.55, 0);
        double radius = Mth.clamp(shot.height() * 2.5 + 1.5, 3.0, 12.0);
        Vec3 eye = player.getEyePosition();
        double toPlayer = Math.atan2(eye.z - anchor.z, eye.x - anchor.x);
        int ticks = shot.has(Feat.BOSS) ? KillCamConfig.ticks() * 3 / 2 : KillCamConfig.ticks();
        cam = new Cam(shot, anchor, radius, toPlayer + 1.9, clock, ticks, held(mc), mc.level);
        if (!shot.preview()) lastShown = clock;
        lastHurtTime = player.hurtTime;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_ATTACK_CRIT, 0.55F, 0.9F));
    }

    static void tick() {
        clock++;
        if (cam == null) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        boolean hurt = player != null && player.hurtTime > lastHurtTime;
        if (player != null) lastHurtTime = player.hurtTime;
        if (player == null || !player.isAlive() || mc.level != cam.level() || mc.screen != null || hurt
                || clock - cam.start() >= cam.ticks() || newlyPressed(mc, cam.held())) {
            cam = null;
        }
    }

    /** The camera's pose this frame, or null when no cam is playing. Called from the camera's setup. */
    public static Pose pose(BlockGetter level, float partialTick) {
        Cam c = cam;
        if (c == null) return null;
        Vec3 center = center(c, partialTick);
        double e = ease(progress(partialTick));
        double angle = c.startAngle() + SWEEP * e;
        double lift = 0.3 + 0.15 * e;
        Vec3 wanted = center.add(Math.cos(angle) * c.radius(), lift * c.radius(), Math.sin(angle) * c.radius());
        BlockHitResult hit = level.clip(new ClipContext(center, wanted, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
                CollisionContext.empty()));
        Vec3 at = wanted;
        if (hit.getType() != HitResult.Type.MISS) {
            Vec3 back = wanted.subtract(center).normalize().scale(0.3);
            at = hit.getLocation().subtract(back);
        }
        Vec3 d = center.subtract(at);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        return new Pose(at, yaw, pitch);
    }

    /** The victim while its body is still on the client (a dying mob falls and slides), else where it died. */
    private static Vec3 center(Cam c, float partialTick) {
        Entity victim = c.level().getEntity(c.shot().victimId());
        if (victim == null) return c.anchor();
        return victim.getPosition(partialTick).add(0, c.shot().height() * 0.55, 0);
    }

    private static double progress(double partialTick) {
        Cam c = cam;
        if (c == null) return 0;
        return Mth.clamp((clock - c.start() + partialTick) / c.ticks(), 0.0, 1.0);
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    private static KeyMapping[] watched(Minecraft mc) {
        var o = mc.options;
        return new KeyMapping[] {o.keyAttack, o.keyUse, o.keyJump, o.keyShift, o.keyUp, o.keyDown, o.keyLeft,
                o.keyRight, o.keyInventory, o.keySprint};
    }

    private static boolean[] held(Minecraft mc) {
        KeyMapping[] keys = watched(mc);
        boolean[] held = new boolean[keys.length];
        for (int i = 0; i < keys.length; i++) held[i] = keys[i].isDown();
        return held;
    }

    /** A key pressed since the cam began ends it; a key already held when it began (running, drawing a bow) does not. */
    private static boolean newlyPressed(Minecraft mc, boolean[] held) {
        KeyMapping[] keys = watched(mc);
        for (int i = 0; i < keys.length; i++) {
            boolean down = keys[i].isDown();
            if (down && !held[i]) return true;
            if (!down) held[i] = false;
        }
        return false;
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Cam c = cam;
        Minecraft mc = Minecraft.getInstance();
        if (c == null || mc.options.hideGui) return;
        float partial = delta.getGameTimeDeltaPartialTick(false);
        double in = clock - c.start() + partial;
        double fade = Mth.clamp(Math.min(in, c.ticks() - in) / FADE_TICKS, 0.0, 1.0);
        int bar = (int) Math.round(g.guiHeight() * 0.11 * ease(fade));
        if (bar <= 0) return;
        g.fill(0, 0, g.guiWidth(), bar, 0xFF000000);
        g.fill(0, g.guiHeight() - bar, g.guiWidth(), g.guiHeight(), 0xFF000000);
        int alpha = (int) (255 * fade) << 24;
        if (alpha == 0) return;
        Shot s = c.shot();
        int y = g.guiHeight() - bar + (bar - mc.font.lineHeight * 2 - 2) / 2;
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() / 2.0F, y, 0);
        g.pose().scale(1.5F, 1.5F, 1.0F);
        g.drawCenteredString(mc.font, headline(s), 0, -2, 0xFFD27A | alpha);
        g.pose().popPose();
        Component tags = tags(s);
        if (tags != null) g.drawCenteredString(mc.font, tags, g.guiWidth() / 2, y + mc.font.lineHeight + 4, 0xB8B0A0 | alpha);
    }

    static Component headline(Shot s) {
        return switch (s.headline()) {
            case BOSS -> Component.translatable("exile_core.killcam.boss", s.victim());
            case LONG_SHOT -> Component.translatable("exile_core.killcam.long_shot", Math.round(s.distance()));
            case MULTI_KILL -> s.streak() >= 5
                    ? Component.translatable("exile_core.killcam.rampage", s.streak())
                    : Component.translatable("exile_core.killcam.multi_kill." + s.streak());
            case ONE_BLOW -> Component.translatable("exile_core.killcam.one_blow", s.victim());
            case HEADSHOT -> Component.translatable("exile_core.killcam.headshot");
            case AERIAL -> Component.translatable("exile_core.killcam.aerial");
        };
    }

    /** The other feats, small, under the headline: "headshot · from the air". */
    static Component tags(Shot s) {
        List<Component> parts = new ArrayList<>();
        for (Feat f : Feat.values()) {
            if (f != s.headline() && s.has(f)) parts.add(Component.translatable("exile_core.killcam.tag." + f.name().toLowerCase()));
        }
        if (parts.isEmpty()) return null;
        Component out = parts.get(0).copy();
        for (int i = 1; i < parts.size(); i++) out = out.copy().append(" · ").append(parts.get(i));
        return out;
    }
}
