package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.DeckRules;
import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The cloud deck between the overworld and the Welkin (docs/welkin.md). From the overworld: blocky cloud banks from
 * {@link Welkin#DECK_BASE} up, over the chunks whose ground reaches them ({@link DeckFootprint}), so the great
 * mountains run up into cloud and their cut tops never show. From the Welkin: a sea of cloud at {@link Welkin#SEA_TOP}
 * to the horizon, dark and swollen over storms and lit by their lightning ({@link SeaWeather}). Flying through the
 * deck, in either dimension, the fog closes to a whiteout. Each mesh stays on the GPU ({@link DeckBuffer}) and is
 * rebuilt at most once a tick (every frame only while lightning is lit in the sea), when its key changes.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class CloudDeck {
    static final ResourceLocation TEXTURE = ExileWilderness.id("textures/environment/cloud_deck.png");
    /** The overworld's banks are this thick: past the top of the world, so nothing pokes out. */
    static final int BANK_TOP = 336;
    /** Blocks of cloud per repeat of the texture. */
    static final float TILE = 96f;
    /** The nearest the fog closes in, in blocks, deep inside the deck. */
    static final float WHITEOUT = 5f;
    /** Blocks the cloud texture drifts east each tick. */
    static final double DRIFT = 0.03;

    /**
     * What a mesh was built for; the same key draws the kept mesh. No level in it (a key mustn't keep a left world):
     * the banks' version changes with the level, and a new Welkin level comes at a later tick.
     */
    private record SeaKey(long tick, double x, double z, float radius) {
    }

    private record BankKey(long tick, int version, int chunkX, int chunkZ, boolean tops) {
    }

    private static final DeckBuffer SEA = new DeckBuffer();
    private static final DeckBuffer BANKS = new DeckBuffer();
    private static SeaKey seaKey;
    private static BankKey bankKey;

    private CloudDeck() {
    }

    /** How deep in the deck the camera is: 0 in open air, 1 in the whiteout. */
    static float depth(Level level, double y) {
        if (level.dimension() == Level.OVERWORLD) {
            return DeckRules.closed(y, Welkin.FOG_BELOW, Welkin.WHITE_FROM);
        }
        if (Welkin.is(level)) {
            return DeckRules.closed(y, Welkin.FOG_ABOVE, Welkin.WHITE_TO);
        }
        return 0f;
    }

    @SubscribeEvent
    static void fog(ViewportEvent.RenderFog event) {
        ClientLevel level = Minecraft.getInstance().level;
        Camera camera = event.getCamera();
        if (level == null || camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        float t = depth(level, camera.getPosition().y);
        if (t <= 0f) {
            return;
        }
        float far = DeckRules.fogEnd(event.getFarPlaneDistance(), WHITEOUT, t);
        event.setNearPlaneDistance(Mth.lerp(t, Math.min(event.getNearPlaneDistance(), far), far * 0.2f));
        event.setFarPlaneDistance(far);
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void fogColour(ViewportEvent.ComputeFogColor event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        float t = depth(level, event.getCamera().getPosition().y);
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
        if (level == null) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean welkin = Welkin.is(level);
        LongSet banks = welkin ? null : level.dimension() == Level.OVERWORLD ? DeckFootprint.banks() : null;
        if (!welkin && (banks == null || banks.isEmpty())) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        long tick = level.getGameTime();
        float fogStart = RenderSystem.getShaderFogStart();
        float fogEnd = RenderSystem.getShaderFogEnd();
        FogShape fogShape = RenderSystem.getShaderFogShape();
        DeckBuffer mesh;
        if (welkin) {
            float radius = mc.gameRenderer.getDepthFar() * 0.9f;
            float cell = DeckMesh.cell(radius);
            double ox = Math.floor(cam.x / cell) * cell;
            double oz = Math.floor(cam.z / cell) * cell;
            SeaKey key = new SeaKey(tick, ox, oz, radius);
            if (SeaWeather.flashing() || !key.equals(seaKey)) {
                seaKey = key;
                SeaWeather.frame(level, partial);
                BufferBuilder b = begin();
                DeckMesh.sea(b, ox, oz, tick * DRIFT, level.getCloudColor(partial), radius, Welkin.SEA_TOP, SeaWeather::at);
                SEA.upload(b.build(), ox, 0, oz);
            }
            mesh = SEA;
            // The sea reads to the horizon and closes with the deck; terrain keeps its own fog.
            float end = DeckRules.fogEnd(radius, WHITEOUT, depth(level, cam.y));
            RenderSystem.setShaderFogStart(end * 0.35f);
            RenderSystem.setShaderFogEnd(end);
            RenderSystem.setShaderFogShape(FogShape.CYLINDER);
        } else {
            int chunkX = SectionPos.blockToSectionCoord(cam.x);
            int chunkZ = SectionPos.blockToSectionCoord(cam.z);
            BankKey key = new BankKey(tick, DeckFootprint.version(), chunkX, chunkZ, cam.y > BANK_TOP);
            if (!key.equals(bankKey)) {
                bankKey = key;
                double ox = chunkX << 4;
                double oz = chunkZ << 4;
                BufferBuilder b = begin();
                DeckMesh.banks(b, ox, oz, tick * DRIFT, level.getCloudColor(partial), banks, Welkin.DECK_BASE, BANK_TOP,
                        key.tops());
                BANKS.upload(b.build(), ox, 0, oz);
            }
            mesh = BANKS;
        }
        RenderSystem.setShader(GameRenderer::getRendertypeCloudsShader);
        RenderSystem.setShaderTexture(0, TEXTURE);
        FogRenderer.levelFogColor();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        mesh.draw(cam);
        RenderSystem.enableCull();
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
        RenderSystem.setShaderFogShape(fogShape);
    }

    private static BufferBuilder begin() {
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
    }
}
