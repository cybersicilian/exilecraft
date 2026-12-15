package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowNet;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowRegistry;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarEntity;
import com.cybersicilian.exile_frontier.reach.client.BrokenSkyRenderer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Random;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The drawn half of the Hollow Star's fight (docs/bosses/20-hollow-star.md; #3200).
 *
 * <p><b>Its dark</b> ({@code HollowNightFog} in the plan): once the Star has opened, a player in its arena sees only as
 * far as its synced sight; the fog closes to that distance and goes black, easing as the sight changes.
 *
 * <p><b>The dazzle</b>: the Glare's tell whitens the screen's edge for whoever faces the Star, and its flash washes
 * the screen 85% white, fading over the ticks the server sends (60, or 20 behind a Prismium lens).
 *
 * <p><b>The stars home</b>: while the Star dies the sky over it fills with stars, and once it has fallen in a world
 * ({@code boss/hollow_star}) the overworld's night sky is full: no gaps, and none of the broken sky's cracks.
 *
 * <p>The Hollow motes draw as the dust the server sends until their model is made.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HollowStarClient {
    private static final ResourceLocation DAZZLE = ExileFrontier.id("hollow_dazzle");
    /** How far past its arena's middle the dark still holds, and how fast the fog eases to a new sight. */
    private static final double DARK_REACH = 100.0;
    private static final float EASE = 0.06F, WASH = 0.85F, EDGE = 0.55F;
    private static final int STARS = 900, FILL_FROM = 140, FILL_TICKS = 160;
    /** The widest sight of its dark (the plan's 40 blocks): past it the fog's colour comes back. */
    private static final float FULL_SIGHT = 40.0F;

    private static @Nullable HollowStarEntity star;
    /** The fog's far edge now, in blocks; 0 while there is no dark. */
    private static float sight;
    private static int flashTicks, flashLeft, edgeTicks, edgeLeft;
    private static volatile boolean home;
    /** The level a Star was last seen dying in, and how far its sky had filled: it stays full there this session. */
    private static @Nullable ResourceKey<Level> filled;
    private static float fill;
    private static final float[][] SKY = sky();
    /** The Echoes set in the sky (bit 0 the Fall, 1 the Chord, 2 the Voice), and where each one's fixed star hangs:
     * direction, then red, green, blue. They do not wheel with the night. */
    private static volatile int echoStars;
    private static final float[][] ECHO_SKY = {
            {-0.62F, 0.74F, 0.26F, 1.0F, 0.78F, 0.55F},   // the Remembered Fall: ember
            {0.0F, 0.86F, -0.51F, 0.72F, 0.86F, 1.0F},    // the Broken Chord: blue-white
            {0.62F, 0.74F, 0.26F, 1.0F, 1.0F, 0.86F}};    // the First Voice: pale gold

    private HollowStarClient() {
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        HollowNet.onDazzle = HollowStarClient::dazzle;
        HollowNet.onStars = s -> {
            home = s.home();
            com.cybersicilian.exile_core.sky.StarsHome.set(s.home()); // shader packs fill their own sky by it
        };
        NeoForge.EVENT_BUS.addListener(HollowStarClient::tick);
        NeoForge.EVENT_BUS.addListener(HollowStarClient::fog);
        NeoForge.EVENT_BUS.addListener(HollowStarClient::fogColour);
        NeoForge.EVENT_BUS.addListener(HollowStarClient::renderSky);
        HollowNet.onEchoStars = s -> echoStars = s.mask();
        NeoForge.EVENT_BUS.addListener(HollowStarClient::renderEchoStars);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(HollowRegistry.HOLLOW_MOTE.get(), NoopRenderer::new); // its dust until its model (#3200)
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(DAZZLE, HollowStarClient::wash);
    }

    private static void dazzle(HollowNet.Dazzle msg) {
        int ticks = Math.max(1, msg.ticks());
        if (msg.tell()) {
            edgeTicks = edgeLeft = ticks;
        } else {
            flashTicks = flashLeft = ticks;
            edgeLeft = 0;
        }
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (flashLeft > 0) flashLeft--;
        if (edgeLeft > 0) edgeLeft--;
        if (mc.level == null || mc.player == null) {
            star = null;
            sight = 0.0F;
            filled = null;
            return;
        }
        if (home && mc.level.dimension() == Level.OVERWORLD && BrokenSkyRenderer.isBroken()) {
            BrokenSkyRenderer.setBroken(false); // the stars are home: the sky is whole again
        }
        if (star == null || star.isRemoved() || star.level() != mc.level || mc.player.tickCount % 20 == 0) {
            star = null;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof HollowStarEntity s) {
                    star = s;
                    break;
                }
            }
        }
        float want = 0.0F;
        if (star != null) {
            if (star.sight() > 0 && star.distanceToSqr(mc.player) < DARK_REACH * DARK_REACH) want = star.sight();
            if (star.deathTime > FILL_FROM) {
                filled = mc.level.dimension();
                fill = Mth.clamp((star.deathTime - FILL_FROM) / (float) FILL_TICKS, 0.0F, 1.0F);
            }
        }
        if (want <= 0.0F) {
            sight = 0.0F;
        } else {
            if (sight <= 0.0F) sight = Math.max(want, mc.gameRenderer.getRenderDistance()); // it closes in from the view's edge
            sight += (want - sight) * EASE;
        }
    }

    // ---- its dark ----

    private static void fog(ViewportEvent.RenderFog event) {
        if (sight <= 0.0F || event.getType() != FogType.NONE) return;
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN && event.getMode() != FogRenderer.FogMode.FOG_SKY) return;
        if (sight >= event.getFarPlaneDistance()) return;
        event.setFarPlaneDistance(sight);
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), sight * 0.35F));
        event.setCanceled(true);
    }

    private static void fogColour(ViewportEvent.ComputeFogColor event) {
        if (sight <= 0.0F) return;
        float lit = Mth.clamp((sight - FULL_SIGHT) / 160.0F, 0.0F, 1.0F); // as the dark thins, the colour comes back
        event.setRed(event.getRed() * lit + 0.02F * (1.0F - lit));
        event.setGreen(event.getGreen() * lit + 0.02F * (1.0F - lit));
        event.setBlue(event.getBlue() * lit + 0.04F * (1.0F - lit));
    }

    // ---- the dazzle ----

    private static void wash(GuiGraphics g, DeltaTracker delta) {
        int w = g.guiWidth(), h = g.guiHeight();
        float scale = Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        scale = 0.4F + 0.6F * scale; // never off: the dazzle is the attack; the accessibility slider softens it
        if (flashLeft > 0) {
            float a = WASH * scale * flashLeft / (float) flashTicks;
            g.fill(0, 0, w, h, white(a));
        }
        if (edgeLeft > 0) {
            int clear = 0x00FFFFFF, edge = white(EDGE * scale * Math.min(1.0F, edgeLeft / (float) Math.max(1, edgeTicks) + 0.5F));
            int band = Math.max(8, h / 5);
            g.fillGradient(0, 0, w, band, edge, clear);
            g.fillGradient(0, h - band, w, h, clear, edge);
        }
    }

    private static int white(float alpha) {
        return (int) (Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F) << 24 | 0xFFFFFF;
    }

    // ---- the stars home ----

    /** The full starfield: directions on the sky's sphere with a size and a warmth each, the same in every world. */
    private static float[][] sky() {
        Random r = new Random(0x57A125L);
        float[][] out = new float[STARS][];
        for (int i = 0; i < STARS; i++) {
            double y = r.nextDouble() * 2.0 - 1.0, a = r.nextDouble() * Math.PI * 2.0, flat = Math.sqrt(1.0 - y * y);
            out[i] = new float[]{(float) (Math.cos(a) * flat), (float) y, (float) (Math.sin(a) * flat),
                    0.18F + r.nextFloat() * r.nextFloat() * 0.5F, r.nextFloat(), r.nextFloat() * 6.28F};
        }
        return out;
    }

    /**
     * The Echoes' stars (#3454): one large fixed star for each Echo set in the sky, always in the Dark Realm's black
     * sky and by night over the overworld. Each is a four-pointed star of two crossed quads.
     */
    private static void renderEchoStars(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || echoStars == 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float amount;
        if (mc.level.dimension().location().equals(HollowRegistry.DARK_REALM)) amount = 1.0F;
        else if (mc.level.dimension() == Level.OVERWORLD) {
            amount = Math.min(1.0F, mc.level.getStarBrightness(partial) * 2.0F * (1.0F - mc.level.getRainLevel(partial)));
        } else return;
        if (amount <= 0.01F) return;
        float time = mc.level.getGameTime() + partial;
        Matrix4f pose = new Matrix4f(event.getModelViewMatrix());
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Vector3f d = new Vector3f(), u = new Vector3f(), v = new Vector3f();
        for (int i = 0; i < ECHO_SKY.length; i++) {
            if ((echoStars >> i & 1) == 0) continue;
            float[] s = ECHO_SKY[i];
            d.set(s[0], s[1], s[2]).normalize();
            u.set(0.0F, 1.0F, 0.0F).cross(d).normalize();
            v.set(d).cross(u).normalize();
            float a = amount * (0.85F + 0.15F * Mth.sin(time * 0.05F + i * 2.1F));
            float x = d.x * 90.0F, y = d.y * 90.0F, z = d.z * 90.0F;
            // Two thin crossed quads: a long arm along u, a long arm along v.
            for (int arm = 0; arm < 2; arm++) {
                float lu = arm == 0 ? 2.6F : 0.5F, lv = arm == 0 ? 0.5F : 2.6F;
                buf.addVertex(pose, x - u.x * lu - v.x * lv, y - u.y * lu - v.y * lv, z - u.z * lu - v.z * lv).setColor(s[3], s[4], s[5], a);
                buf.addVertex(pose, x + u.x * lu - v.x * lv, y + u.y * lu - v.y * lv, z + u.z * lu - v.z * lv).setColor(s[3], s[4], s[5], a);
                buf.addVertex(pose, x + u.x * lu + v.x * lv, y + u.y * lu + v.y * lv, z + u.z * lu + v.z * lv).setColor(s[3], s[4], s[5], a);
                buf.addVertex(pose, x - u.x * lu + v.x * lv, y - u.y * lu + v.y * lv, z - u.z * lu + v.z * lv).setColor(s[3], s[4], s[5], a);
            }
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void renderSky(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float amount = 0.0F;
        if (mc.level.dimension() == filled) amount = fill;
        if (home && mc.level.dimension() == Level.OVERWORLD) {
            amount = Math.max(amount, mc.level.getStarBrightness(partial) * 2.0F * (1.0F - mc.level.getRainLevel(partial)));
        }
        if (amount <= 0.01F) return;
        amount = Math.min(1.0F, amount);
        int shown = (int) (STARS * amount); // they come a few at a time as the sky fills
        if (shown <= 0) return;
        float time = mc.level.getGameTime() + partial;
        Matrix4f pose = new Matrix4f(event.getModelViewMatrix())
                .rotateY(-Mth.HALF_PI).rotateX(mc.level.getTimeOfDay(partial) * Mth.TWO_PI); // the stars wheel with the sky

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Vector3f d = new Vector3f(), u = new Vector3f(), v = new Vector3f();
        for (int i = 0; i < shown; i++) {
            float[] s = SKY[i];
            d.set(s[0], s[1], s[2]);
            u.set(0.0F, 1.0F, 0.0F);
            if (Math.abs(s[1]) > 0.95F) u.set(1.0F, 0.0F, 0.0F);
            u.cross(d).normalize().mul(s[3]);
            v.set(d).cross(u).normalize().mul(s[3]);
            float twinkle = 0.75F + 0.25F * Mth.sin(time * 0.08F + s[5]);
            float a = amount * twinkle, warm = s[4];
            // Most are the hoard's blue-white; a few starglass-warm.
            float red = warm > 0.8F ? 1.0F : 0.81F, green = warm > 0.8F ? 0.9F : 0.89F, blue = warm > 0.8F ? 0.72F : 1.0F;
            float x = s[0] * 90.0F, y = s[1] * 90.0F, z = s[2] * 90.0F;
            buf.addVertex(pose, x - u.x - v.x, y - u.y - v.y, z - u.z - v.z).setColor(red, green, blue, a);
            buf.addVertex(pose, x + u.x - v.x, y + u.y - v.y, z + u.z - v.z).setColor(red, green, blue, a);
            buf.addVertex(pose, x + u.x + v.x, y + u.y + v.y, z + u.z + v.z).setColor(red, green, blue, a);
            buf.addVertex(pose, x - u.x + v.x, y - u.y + v.y, z - u.z + v.z).setColor(red, green, blue, a);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
