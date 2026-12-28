package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;

/**
 * Draws anything in a book's hand: a scene (a creature, a plant, a block) is rendered offscreen as usual, then laid on
 * the page as a pencil sketch by the {@code exile_core:sketch} shader (outline and creases from edges, shading from
 * cross-hatching, graphite grain), over as much watercolour of its own colours as the caller asks for (a bestiary page
 * paints more of its creature the more it has been studied). Only ink and paint reach the page, so the paper shows
 * through. Used by the Ledger's Bestiary; any page with a picture can use it.
 *
 * <p>The scene draws at its real screen position into a window-sized buffer, so it needs no projection of its own and
 * scissoring still works. If the shader failed to load, the scene is drawn plainly.
 */
public final class SketchFrame {
    static final ResourceLocation SHADER_ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "sketch");
    /** Hatch pitch in GUI pixels. */
    static final float SPACING = 2.5f;

    private static @Nullable ShaderInstance shader;
    private static @Nullable RenderTarget canvas;

    private static int active;

    private SketchFrame() {}

    /** Exclusive transfer. A cinematic never writes a target still being drawn or sampled. */
    public static @Nullable TextureTarget takeIdle(int width, int height) {
        if (active != 0 || !(canvas instanceof TextureTarget target) || target.width != width || target.height != height)
            return null;
        canvas = null;
        return target;
    }

    public static boolean restoreIdle(TextureTarget target) {
        if (canvas != null || !target.useDepth) return false;
        canvas = target;
        return true;
    }

    private static void disconnected(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        if (!RenderSystem.isOnRenderThread() || active != 0) return;
        if (canvas != null) {
            canvas.destroyBuffers();
            canvas = null;
            Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
        }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(SketchFrame::registerShaders);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SketchFrame::disconnected);
    }

    static void registerShaders(RegisterShadersEvent e) {
        try {
            e.registerShader(new ShaderInstance(e.getResourceProvider(), SHADER_ID, DefaultVertexFormat.POSITION_TEX), s -> shader = s);
        } catch (IOException ex) { // no shader costs the sketch look, not the page
            ExileCore.LOGGER.warn("Could not load the sketch shader: {}", ex.getMessage());
            shader = null;
        }
    }

    /** {@link #draw(GuiGraphics, int, int, int, int, int, float, Consumer)} at the GUI's own size. */
    public static void draw(GuiGraphics g, int x, int y, int w, int h, int ink, Consumer<GuiGraphics> scene) {
        draw(g, x, y, w, h, ink, 1f, 0f, scene);
    }

    /** {@link #draw(GuiGraphics, int, int, int, int, int, float, float, Consumer)} in pencil alone. */
    public static void draw(GuiGraphics g, int x, int y, int w, int h, int ink, float pen, Consumer<GuiGraphics> scene) {
        draw(g, x, y, w, h, ink, pen, 0f, scene);
    }

    /**
     * Draws {@code scene} inside the box at ({@code x}, {@code y}), {@code w} by {@code h} GUI pixels, as a sketch in
     * {@code ink} (ARGB). The scene draws with {@code g} as it would on the page; the box is in the pose's units, which
     * must be unscaled GUI pixels. {@code pen} widens the hatching for a page drawn enlarged (the Ledger's book scale).
     * {@code wash}, 0 to 1, is how much of the scene is painted in watercolour under the pencil: 0 a bare sketch, then a
     * few pale blotches, then more of it, truer and deeper, until 1 paints it all.
     */
    public static void draw(GuiGraphics g, int x, int y, int w, int h, int ink, float pen, float wash, Consumer<GuiGraphics> scene) {
        ShaderInstance sketch = shader;
        Minecraft mc = Minecraft.getInstance();
        if (sketch == null) {
            scene.accept(g);
            return;
        }
        Window window = mc.getWindow();
        active++;
        try {
            RenderTarget target = canvas(window.getWidth(), window.getHeight());
            g.flush();
            target.setClearColor(0f, 0f, 0f, 0f);
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            try {
                scene.accept(g);
                g.flush();
            } finally {
                mc.getMainRenderTarget().bindWrite(true);
            }
            blit(g, sketch, target, window, x, y, w, h, ink, pen, wash);
        } finally {
            active--;
        }
    }

    private static RenderTarget canvas(int width, int height) {
        RenderTarget c = canvas;
        if (c == null) {
            c = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            canvas = c;
        } else if (c.width != width || c.height != height) {
            c.resize(width, height, Minecraft.ON_OSX);
        }
        return c;
    }

    private static void blit(GuiGraphics g, ShaderInstance sketch, RenderTarget target, Window window, int x, int y, int w, int h, int ink, float pen,
            float wash) {
        double scale = window.getGuiScale();
        float u0 = (float) (x * scale / target.width), u1 = (float) ((x + w) * scale / target.width);
        float v0 = 1f - (float) (y * scale / target.height), v1 = 1f - (float) ((y + h) * scale / target.height);
        RenderSystem.setShader(() -> sketch);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        sketch.safeGetUniform("TexelSize").set(1f / target.width, 1f / target.height);
        sketch.safeGetUniform("Spacing").set((float) (SPACING * scale * pen));
        sketch.safeGetUniform("InkColor").set((ink >> 16 & 0xFF) / 255f, (ink >> 8 & 0xFF) / 255f, (ink & 0xFF) / 255f,
                (ink >>> 24) / 255f);
        sketch.safeGetUniform("Wash").set(Math.max(0f, Math.min(1f, wash)));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        Matrix4f pose = g.pose().last().pose();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buf.addVertex(pose, x, y, 0).setUv(u0, v0);
        buf.addVertex(pose, x, y + h, 0).setUv(u0, v1);
        buf.addVertex(pose, x + w, y + h, 0).setUv(u1, v1);
        buf.addVertex(pose, x + w, y, 0).setUv(u1, v0);
        BufferUploader.drawWithShader(buf.buildOrThrow());
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }
}
