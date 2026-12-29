package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.MainTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import static org.lwjgl.opengl.GL32C.*;

/** Scope the format choice to construction of the bundled light target on the render thread. */
public final class VeilLightDepth {
    private static boolean building;

    private VeilLightDepth() {}

    public static void create(Runnable init) {
        RenderSystem.assertOnRenderThread();
        boolean previous = building;
        building = true;
        try {
            init.run();
        } finally {
            building = previous;
        }
    }

    public static int compatible(int format) {
        if (!Minecraft.ON_OSX || !RenderSystem.isOnRenderThread() || !building) return format;
        if (format != GL_DEPTH_COMPONENT && format != GL_DEPTH_COMPONENT32) return format;
        if (!(Minecraft.getInstance().getMainRenderTarget() instanceof MainTarget main)) return format;
        int texture = main.getDepthTextureId();
        if (texture <= 0 || !glIsTexture(texture)) return format;
        int previous = glGetInteger(GL_TEXTURE_BINDING_2D);
        try {
            // macOS chooses 32F for Minecraft's unsized float depth texture, but
            // fixed-point 32 for Veil's renderbuffer. A depth blit requires a match.
            GlStateManager._bindTexture(texture);
            int source = glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_INTERNAL_FORMAT);
            return source == GL_DEPTH_COMPONENT32F ? source : format;
        } finally {
            GlStateManager._bindTexture(previous);
        }
    }
}
