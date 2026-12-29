package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/** Approximate color perception in the world before drawing any HUD or menu. Leave the camera's post effect alone. */
final class ColorVision {
    // Machado et al. (2009), severity 1.0, approximated in the game's display space.
    private record Filter(String verb, float[] red, float[] green, float[] blue) {}
    private static final float[] LUMA = {.213f, .715f, .072f};
    private static final Filter[] FILTERS = {
        new Filter("achromatopsia", LUMA, LUMA, LUMA),
        new Filter("protanopia", new float[]{.152f, 1.053f, -.205f}, new float[]{.115f, .786f, .099f}, new float[]{-.004f, -.048f, 1.052f}),
        new Filter("deuteranopia", new float[]{.367f, .861f, -.228f}, new float[]{.280f, .673f, .047f}, new float[]{-.012f, .043f, .969f}),
        new Filter("tritanopia", new float[]{1.256f, -.077f, -.179f}, new float[]{-.078f, .931f, .147f}, new float[]{.005f, .691f, .304f})
    };

    private ColorVision() {}

    private static TextureTarget swap;
    private static PostPass tint, copy;
    private static Filter active;
    private static boolean failed;

    static void init(IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ColorVision::render);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> reset());
        bus.addListener((RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener((ResourceManagerReloadListener) resources -> reset()));
    }

    private static void reset() {
        if (tint != null) tint.close();
        if (copy != null) copy.close();
        if (swap != null) swap.destroyBuffers();
        tint = copy = null;
        swap = null;
        active = null;
        failed = false;
    }

    private static void render(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Filter wanted = null;
        if (mc.player != null) for (Filter filter : FILTERS) {
            if (Characters.has(mc.player, filter.verb())) {
                wanted = filter;
                break;
            }
        }
        if (wanted == null) {
            if (active != null || failed) reset();
            return;
        }
        RenderTarget target = mc.getMainRenderTarget();
        if (failed || target.width <= 1 || target.height <= 1) return;
        try {
            if (active != wanted || tint.inTarget != target || swap.width != target.width || swap.height != target.height) {
                reset();
                prepare(mc, target, wanted);
            }
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            tint.process(0);
            copy.process(0);
        } catch (IOException | RuntimeException e) {
            reset();
            failed = true;
            ExileCore.LOGGER.warn("Cannot apply character vision. Retrying on resource reload", e);
        } finally {
            target.bindWrite(true);
            RenderSystem.enableDepthTest();
        }
    }

    private static void prepare(Minecraft mc, RenderTarget target, Filter filter) throws IOException {
        swap = new TextureTarget(target.width, target.height, false, Minecraft.ON_OSX);
        tint = new PostPass(mc.getResourceManager(), "color_convolve", target, swap, false);
        copy = new PostPass(mc.getResourceManager(), "blit", swap, target, false);
        Matrix4f ortho = new Matrix4f().setOrtho(0, target.width, 0, target.height, .1f, 1000);
        tint.setOrthoMatrix(ortho);
        copy.setOrthoMatrix(ortho);
        tint.getEffect().safeGetUniform("Saturation").set(1f);
        tint.getEffect().safeGetUniform("RedMatrix").set(filter.red());
        tint.getEffect().safeGetUniform("GreenMatrix").set(filter.green());
        tint.getEffect().safeGetUniform("BlueMatrix").set(filter.blue());
        active = filter;
    }
}
