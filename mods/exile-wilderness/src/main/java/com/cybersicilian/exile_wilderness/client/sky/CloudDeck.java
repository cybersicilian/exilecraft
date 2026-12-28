package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.CloudCover;
import com.cybersicilian.exile_wilderness.world.sky.DeckRules;
import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The cloud layer between the overworld and the Welkin (docs/welkin.md). From the overworld: the layer's underside at
 * {@link Welkin#DECK_BASE} over the whole sky, broken over the lowlands and closed over and round every mountain that
 * reaches it ({@link CloudCover}), so a great mountain runs up into cloud and where the overworld stops never shows.
 * From the Welkin: a sea of cloud at {@link Welkin#SEA_TOP} to the horizon, dark and swollen over storms and lit by
 * their lightning ({@link SeaWeather}). Inside the cloud, in either dimension, you see {@link DeckRules#IN_CLOUD}
 * blocks: the crossing is in there, and the terrain is the same on both sides, so the slope goes on in sight. Each
 * mesh stays on the GPU ({@link DeckBuffer}) and is rebuilt at most once a tick (every frame only while lightning is
 * lit in the sea), when its key changes.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class CloudDeck {
    static final ResourceLocation TEXTURE = ExileWilderness.id("textures/environment/cloud_deck.png");
    /**
     * Blocks of cloud per repeat of the texture: its billows are 50 to 200 blocks wide, nothing finer, so the layer
     * doesn't alias into a lattice toward the horizon (tools/textures/cloud_deck.py; the 96-block streaky tile did).
     */
    static final float TILE = 768f;
    /** Blocks the cloud texture and the layer's breaks drift east each tick. */
    static final double DRIFT = 0.03;
    /** Ticks between rebuilds for the drift: 0.12 blocks a step, five a second. */
    private static final int STEP = 4;

    /**
     * What a mesh was built for; the same key draws the kept mesh. No level in it (a key mustn't keep a left world):
     * the footprint's version changes with the level, and a new Welkin level comes at a later tick.
     */
    private record Key(long tick, double x, double z, float radius, int shown, int footprint) {
    }

    private static final DeckBuffer SEA = new DeckBuffer();
    private static final DeckBuffer UNDERSIDE = new DeckBuffer();
    private static ResourceKey<Level> lastDimension;
    private static Key seaKey;
    private static Key undersideKey;

    @SubscribeEvent
    static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        SEA.close();
        UNDERSIDE.close();
        seaKey = undersideKey = null;
        lastDimension = null;
    }

    private CloudDeck() {
    }

    @SubscribeEvent
    static void fog(ViewportEvent.RenderFog event) {
        ClientLevel level = Minecraft.getInstance().level;
        Camera camera = event.getCamera();
        if (level == null || camera.getFluidInCamera() != FogType.NONE || !layered(level)) {
            return;
        }
        boolean welkin = Welkin.is(level);
        double eye = camera.getPosition().y;
        float far = event.getFarPlaneDistance();
        float end = DeckRules.fog(welkin, eye, far);
        if (end >= far) {
            return;
        }
        float t = DeckRules.depth(welkin, eye);
        event.setNearPlaneDistance(Mth.lerp(t, Math.min(event.getNearPlaneDistance(), end), end * 0.2f));
        event.setFarPlaneDistance(end);
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void fogColour(ViewportEvent.ComputeFogColor event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !layered(level)) {
            return;
        }
        float t = DeckRules.depth(Welkin.is(level), event.getCamera().getPosition().y);
        if (t <= 0f) {
            return;
        }
        Vec3 cloud = level.getCloudColor((float) event.getPartialTick());
        event.setRed(Mth.lerp(t, event.getRed(), (float) cloud.x));
        event.setGreen(Mth.lerp(t, event.getGreen(), (float) cloud.y));
        event.setBlue(Mth.lerp(t, event.getBlue(), (float) cloud.z));
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (DeckBuffer.RETIRE_UNUSED) {
            var dimension = level == null ? null : level.dimension();
            if (lastDimension != dimension) {
                seaKey = undersideKey = null;
                lastDimension = dimension;
            }
        }
        if (level == null || !layered(level)) {
            retireInactive(false, false);
            return;
        }
        boolean welkin = Welkin.is(level);
        Vec3 cam = event.getCamera().getPosition();
        // Seen from outside only: inside the cloud there is fog, not a sheet.
        float shown = welkin ? DeckRules.seaShown(cam.y) : DeckRules.undersideShown(cam.y);
        retireInactive(shown > 0f && welkin, shown > 0f && !welkin);
        if (shown <= 0f) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        // The mesh is rebuilt (65x65 cover noise, 4,096 quads, an upload) when what it shows changes, the drift in
        // STEP-tick steps rather than every tick (FPS pass, 4 Dec), and a fade read in 1/64ths.
        long tick = Math.floorDiv(level.getGameTime(), STEP) * STEP;
        float radius = mc.gameRenderer.getDepthFar() * 0.9f;
        float cell = DeckMesh.cell(radius);
        double ox = Math.floor(cam.x / cell) * cell;
        double oz = Math.floor(cam.z / cell) * cell;
        Key key = new Key(tick, ox, oz, radius, Math.round(shown * 64f), welkin ? 0 : DeckFootprint.version());
        DeckBuffer mesh = welkin ? SEA : UNDERSIDE;
        if ((welkin && SeaWeather.flashing()) || !key.equals(welkin ? seaKey : undersideKey)) {
            BufferBuilder b = begin();
            Vec3 colour = level.getCloudColor(partial);
            double drift = tick * DRIFT;
            if (welkin) {
                seaKey = key;
                SeaWeather.frame(level, partial);
                DeckMesh.sea(b, ox, oz, drift, colour, radius, Welkin.SEA_TOP, shown, SeaWeather::at);
            } else {
                undersideKey = key;
                DeckMesh.underside(b, ox, oz, drift, colour, radius, Welkin.DECK_BASE, shown,
                        cover(mc, cam, cell, drift));
            }
            mesh.upload(b.build(), ox, 0, oz);
        }
        float fogStart = RenderSystem.getShaderFogStart();
        float fogEnd = RenderSystem.getShaderFogEnd();
        FogShape fogShape = RenderSystem.getShaderFogShape();
        // The layer reads to the horizon and closes with the cloud; terrain keeps its own fog.
        float end = DeckRules.fogEnd(radius, DeckRules.IN_CLOUD, DeckRules.depth(welkin, cam.y));
        RenderSystem.setShaderFogStart(end * 0.35f);
        RenderSystem.setShaderFogEnd(end);
        RenderSystem.setShaderFogShape(FogShape.CYLINDER);
        RenderSystem.setShader(GameRenderer::getRendertypeCloudsShader);
        // Linear, so the billows blend between texels rather than show them (a resource reload makes the texture anew).
        mc.getTextureManager().getTexture(TEXTURE).setFilter(true, false);
        RenderSystem.setShaderTexture(0, TEXTURE);
        FogRenderer.levelFogColor();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        // The underside is broken, and the sea fades in as the eye leaves the cloud.
        boolean blend = !welkin || shown < 1f;
        if (blend) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        } else {
            RenderSystem.disableBlend();
        }
        RenderSystem.disableCull();
        mesh.draw(cam);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
        RenderSystem.setShaderFogShape(fogShape);
    }

    /** Keep active keys in sync with their buffers so returning to a retired deck rebuilds it. */
    private static void retireInactive(boolean seaActive, boolean undersideActive) {
        if (!DeckBuffer.RETIRE_UNUSED) return;
        long now = System.nanoTime();
        if (seaActive) SEA.active();
        else if (SEA.inactive(now)) seaKey = null;
        if (undersideActive) UNDERSIDE.active();
        else if (UNDERSIDE.inactive(now)) undersideKey = null;
    }

    /** Whether the level has the cloud layer: the overworld under it, the Welkin over it. */
    private static boolean layered(Level level) {
        return Welkin.is(level) || level.dimension() == Level.OVERWORLD;
    }

    /**
     * Whether the layer's underside stands in for vanilla's clouds in this level ({@code OwnCloudsMixin}): the
     * overworld only. In the Welkin vanilla's clouds are the cloud sea's tops ({@link WelkinEffects}).
     */
    public static boolean ownsClouds(Level level) {
        return level != null && level.dimension() == Level.OVERWORLD;
    }

    /**
     * The overworld's cover: the broken layer, closed round the mountains that reach it. A grid point lies within a
     * cell of any point it shades, so the closed cloud reaches a cell further than {@link CloudCover#reach}.
     */
    private static DeckMesh.Cover cover(Minecraft mc, Vec3 cam, float cell, double drift) {
        float reach = CloudCover.reach(mc.gameRenderer.getRenderDistance()) + cell;
        int half = mc.options.getEffectiveRenderDistance() + 2 + Mth.ceil((reach + CloudCover.THIN_OUT) / 16f);
        DeckFootprint.Distances near = DeckFootprint.distances(SectionPos.blockToSectionCoord(cam.x),
                SectionPos.blockToSectionCoord(cam.z), half);
        return (x, z) -> Math.max(CloudCover.broken(x, z, drift), CloudCover.lent(near.blocks(x, z), reach, x, z));
    }

    private static BufferBuilder begin() {
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
    }
}
