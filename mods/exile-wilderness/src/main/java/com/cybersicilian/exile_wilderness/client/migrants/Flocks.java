package com.cybersicilian.exile_wilderness.client.migrants;

import com.cybersicilian.exile.rules.migration.Migration;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_core.client.perf.PerfClient;
import com.cybersicilian.exile_wilderness.client.gpu.DrawStats;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.lwjgl.opengl.GL;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/**
 * Geese overhead (docs/migrants.md, #1780): in a place's autumn a V of them flies toward the equator, in its spring
 * back toward the pole ({@link Migration#heading}), so a flock is a compass. Drawing only: no entities. Where and when
 * one passes is drawn from the game time and the ground it crosses, so everyone there sees the same flock.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class Flocks {
    /** A flock may cross each cell of this many blocks, once in each of these many ticks, one time in three. */
    private static final int CELL = 384, PERIOD = 2400, ODDS = 3;
    /** How far a flock flies in sight, and blocks a tick: 560 m at 8 m/s. */
    private static final double PATH = 560, SPEED = 0.4;
    /** Flocks fly this high over the sea, under the cloud deck. */
    private static final int LOW = 150, HIGH = 200;
    private static final double SEEN = 320;

    private static final boolean INSTANCES = Boolean.getBoolean("exilecraft.optimize.flockInstances");
    private static final DrawStats CPU = new DrawStats("flock-vanilla");
    private static final BirdBatch BATCH = INSTANCES ? new BirdBatch() : null;
    private static FlockRenderer renderer;
    private static boolean failed, vanillaShader;
    private static java.lang.ref.WeakReference<net.minecraft.client.renderer.ShaderInstance> checked =
            new java.lang.ref.WeakReference<>(null);

    @SubscribeEvent
    static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        if (renderer != null) renderer.close();
        renderer = null;
        CPU.close();
        failed = false;
    }

    private static boolean supported() {
        if (!INSTANCES || failed || !GL.getCapabilities().OpenGL33 || PerfClient.shadersOn()) return false;
        // Minecraft replaces the shader object on resource reload. Never retain the previous generation.
        var current = GameRenderer.getPositionColorShader();
        if (current == null) return false;
        if (checked.get() != current) {
            vanillaShader = matchesVanilla();
            checked = new java.lang.ref.WeakReference<>(current);
        }
        return vanillaShader;
    }

    private static boolean matchesVanilla() {
        var resources = Minecraft.getInstance().getResourceManager();
        for (String ext : new String[]{"vsh", "fsh", "json"}) {
            var id = ResourceLocation.withDefaultNamespace("shaders/core/position_color." + ext);
            var shader = resources.getResource(id);
            if (shader.isEmpty() || !shader.get().sourcePackId().equals("vanilla")) return false;
        }
        return true;
    }

    private static boolean drawInstances() {
        try {
            if (renderer == null) renderer = new FlockRenderer();
            return renderer.draw(BATCH, RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(),
                    RenderSystem.getShaderColor());
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            if (renderer != null) renderer.close();
            renderer = null;
            ExileWilderness.LOGGER.warn("GPU flocks disabled until reconnect", error);
            return false;
        }
    }

    private Flocks() {
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != Level.OVERWORLD || !LocalSeasons.local(level)) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (level.getSkyDarken(partial) < 0.5f || level.getRainLevel(partial) > 0.3f) return;   // by day, in the dry
        Vec3 cam = event.getCamera().getPosition();
        int heading = Migration.heading(LocalSeasons.at(level, cam.x, cam.z), LocalSeasons.latitude(level, cam.x, cam.z));
        if (heading == 0) return;
        long time = level.getGameTime();
        BufferBuilder b = null;
        boolean instances = false;
        int birds = 0;
        int cx = Mth.floor(cam.x / CELL), cz = Mth.floor(cam.z / CELL);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Flock f = flock(cx + dx, cz + dz, Math.floorDiv(time, PERIOD), heading);
                if (f == null) continue;
                double flown = (Math.floorMod(time, PERIOD) - f.start + partial) * SPEED;
                if (flown < 0 || flown > PATH) continue;
                Vec3 lead = f.middle.add(f.way.scale(flown - PATH / 2));
                double far = lead.distanceTo(cam);
                if (far > SEEN) continue;
                // Faint at the ends of its path and the edge of sight, so it comes and goes out of the haze.
                double shown = Math.min(1, Math.min(flown, PATH - flown) / 80) * Math.min(1, (SEEN - far) / 80);
                if (shown <= 0.02) continue;
                if (birds == 0) {
                    instances = supported();
                    if (instances) BATCH.clear();
                    else b = begin();
                }
                birds += f.birds;
                draw(b, f, lead.subtract(cam), time + partial, (int) (shown * 255));
            }
        }
        if (birds == 0) return;
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        try {
            if (instances) {
                if (drawInstances()) return;
                // Busy ring or rejected program. Preserve every bird in this same frame.
                b = begin();
                for (int i = 0; i < birds; i++) {
                    Vector3f fwd = new Vector3f(BATCH.get(i,3), 0, BATCH.get(i,4));
                    bird(b, new Vector3f(BATCH.get(i,0), BATCH.get(i,1), BATCH.get(i,2)), fwd,
                            new Vector3f(-fwd.z, 0, fwd.x), BATCH.get(i,5), Math.round(BATCH.get(i,6)*255));
                }
            }
            MeshData mesh = b.build();
            if (mesh != null) {
                if (DrawStats.enabled()) CPU.uploaded(mesh.vertexBuffer().remaining());
                CPU.begin();
                try { BufferUploader.drawWithShader(mesh); }
                finally { CPU.end(); }
            }
        } finally {
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    private static BufferBuilder begin() {
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    /** A flock's path over a cell: its middle, the way it flies, how many birds and when in the period it sets out. */
    private record Flock(Vec3 middle, Vec3 way, int birds, int start) {
    }

    private static Flock flock(int cx, int cz, long period, int heading) {
        RandomSource r = RandomSource.create(Mth.getSeed(cx, (int) period, cz));
        r.nextLong();
        if (r.nextInt(ODDS) != 0) return null;
        double x = (cx + r.nextDouble()) * CELL, z = (cz + r.nextDouble()) * CELL;
        Vec3 out = new Vec3(x, 0, z);   // south is straight out from the Foundry
        if (out.lengthSqr() < 1) return null;
        return new Flock(new Vec3(x, LOW + r.nextInt(HIGH - LOW), z), out.normalize().scale(-heading),
                9 + 2 * r.nextInt(6), r.nextInt(PERIOD - (int) (PATH / SPEED)));
    }

    /** The V, its lead at {@code at} from the camera: each bird a tapered body, a dark neck and two beating wings. */
    private static void draw(BufferBuilder b, Flock f, Vec3 at, float time, int alpha) {
        Vector3f fwd = f.way.toVector3f(), side = new Vector3f(-fwd.z, 0, fwd.x);
        for (int i = 0; i < f.birds; i++) {
            int rank = (i + 1) / 2, wing = i % 2 == 0 ? 1 : -1;
            float sway = Mth.sin(time * 0.05f + i) * 0.25f;
            Vector3f p = at.toVector3f().add(new Vector3f(fwd).mul(-2.2f * rank)).add(new Vector3f(side).mul(wing * (1.9f * rank + sway)));
            p.y += Mth.sin(time * 0.07f + i * 2) * 0.2f;
            float beat = Mth.sin(time * 0.45f + i * 1.3f) * 0.55f;
            if (b == null) BATCH.add(p.x, p.y, p.z, fwd.x, fwd.z, beat, alpha);
            else bird(b, p, fwd, side, beat, alpha);
        }
    }

    static void bird(BufferBuilder b, Vector3f p, Vector3f fwd, Vector3f side, float beat, int alpha) {
        quad(b, p, fwd, side, -0.75f, -0.05f, 0, -0.75f, 0.05f, 0, 0.35f, 0.16f, 0, 0.35f, -0.16f, 0, 0x6B5F52, alpha);
        quad(b, p, fwd, side, 0.35f, -0.07f, 0, 0.35f, 0.07f, 0, 1.0f, 0.05f, 0.06f, 1.0f, -0.05f, 0.06f, 0x4A4038, alpha);
        for (int s = -1; s <= 1; s += 2) {
            quad(b, p, fwd, side, 0.3f, s * 0.1f, 0.02f, -0.2f, s * 0.1f, 0.02f, -0.25f, s * 0.6f, beat * 0.5f, 0.3f, s * 0.6f, beat * 0.5f, 0x7A6E60, alpha);
            quad(b, p, fwd, side, 0.3f, s * 0.6f, beat * 0.5f, -0.25f, s * 0.6f, beat * 0.5f, -0.25f, s * 1.15f, beat, -0.05f, s * 1.15f, beat, 0x4F463D, alpha);
        }
    }

    /** A quad of four corners, each forward, sideways and up from {@code p}. */
    private static void quad(BufferBuilder b, Vector3f p, Vector3f fwd, Vector3f side, float f1, float s1, float u1,
                             float f2, float s2, float u2, float f3, float s3, float u3, float f4, float s4, float u4, int rgb, int alpha) {
        corner(b, p, fwd, side, f1, s1, u1, rgb, alpha);
        corner(b, p, fwd, side, f2, s2, u2, rgb, alpha);
        corner(b, p, fwd, side, f3, s3, u3, rgb, alpha);
        corner(b, p, fwd, side, f4, s4, u4, rgb, alpha);
    }

    private static void corner(BufferBuilder b, Vector3f p, Vector3f fwd, Vector3f side, float f, float s, float u, int rgb, int alpha) {
        b.addVertex(p.x + fwd.x * f + side.x * s, p.y + u, p.z + fwd.z * f + side.z * s)
                .setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha);
    }
}
