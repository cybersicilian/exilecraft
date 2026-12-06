package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.logic.Territory;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/**
 * The town's edge, an optional layer over the view (T toggles it, and the choice holds between views): a low gilded
 * band standing on the land, or on the treetops, all the way round the {@link Territory} a post acts in. It stands
 * above the fog, so the edge shows where the post can't see. Rebuilt every two seconds as chunks load.
 */
@EventBusSubscriber(modid = ExileCommand.MODID, value = Dist.CLIENT)
public final class TerritoryLayer {
    static final int COLOR = 0x90FFC23A, REBUILD_TICKS = 40;
    /** The band's height above the land, and how far it sinks into it. */
    private static final float RISE = 2.5F, SINK = 0.5F;
    /** Blocks per segment of the ring. */
    private static final double STEP = 2;

    private static final Logger LOG = LogUtils.getLogger();
    private static boolean shown = true;
    @Nullable private static Territory land;
    @Nullable private static VertexBuffer mesh;
    private static int sinceBuild;
    /** Segments drawn at the last rebuild, logged when it changes. */
    private static int built = -1;

    private TerritoryLayer() {
    }

    static void begin(Territory t) {
        end();
        land = t.bounded() && t.radius() > 0 ? t : null;
        built = -1;
        sinceBuild = REBUILD_TICKS;
    }

    static void end() {
        land = null;
        if (mesh != null) {
            mesh.close();
            mesh = null;
        }
    }

    static void toggle() {
        shown = !shown;
    }

    static boolean shown() {
        return shown;
    }

    static void tick(Level level) {
        Territory t = land;
        if (t == null || ++sinceBuild < REBUILD_TICKS) return;
        sinceBuild = 0;
        rebuild(level, t);
    }

    private static void rebuild(Level level, Territory t) {
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int n = Math.max(64, (int) Math.ceil(2 * Math.PI * t.radius() / STEP));
        int segments = 0;
        int a = COLOR >>> 24, r = COLOR >> 16 & 0xFF, g = COLOR >> 8 & 0xFF, bl = COLOR & 0xFF;
        for (int i = 0; i < n; i++) {
            double a0 = 2 * Math.PI * i / n, a1 = 2 * Math.PI * (i + 1) / n;
            float x0 = (float) (Math.cos(a0) * t.radius()), z0 = (float) (Math.sin(a0) * t.radius());
            float x1 = (float) (Math.cos(a1) * t.radius()), z1 = (float) (Math.sin(a1) * t.radius());
            int wx = t.cx() + (int) Math.floor(x0 + 0.5), wz = t.cz() + (int) Math.floor(z0 + 0.5);
            if (!level.hasChunk(SectionPos.blockToSectionCoord(wx), SectionPos.blockToSectionCoord(wz))) continue;
            float y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, wx, wz);
            b.addVertex(x0, y - SINK, z0).setColor(r, g, bl, a);
            b.addVertex(x0, y + RISE, z0).setColor(r, g, bl, a);
            b.addVertex(x1, y + RISE, z1).setColor(r, g, bl, a);
            b.addVertex(x1, y - SINK, z1).setColor(r, g, bl, a);
            segments++;
        }
        if (segments != built) {
            built = segments;
            LOG.info("Town edge: {} of {} segments on loaded land", segments, n);
        }
        MeshData data = b.build();
        if (data == null) return;
        if (mesh == null) mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        mesh.bind();
        mesh.upload(data);
        VertexBuffer.unbind();
    }

    @SubscribeEvent
    static void onStage(RenderLevelStageEvent e) {
        Territory t = land;
        if (!shown || t == null || mesh == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Vec3 cam = e.getCamera().getPosition();
        Matrix4f view = new Matrix4f(e.getModelViewMatrix())
                .translate((float) (t.cx() + 0.5 - cam.x), (float) -cam.y, (float) (t.cz() + 0.5 - cam.z));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        mesh.bind();
        mesh.drawWithShader(view, e.getProjectionMatrix(), GameRenderer.getPositionColorShader());
        VertexBuffer.unbind();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
