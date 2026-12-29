package com.cybersicilian.exile.compat.ars;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.ref.WeakReference;
import net.neoforged.fml.loading.LoadingModList;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL32C.*;

/** Private Sky Weave depth is cleared before every draw. Only the color is sampled between passes. */
public final class SkyDepth {
    private static SkyDepth current;
    private final WeakReference<TextureTarget> owner;
    private final int depth;
    private boolean small;

    private SkyDepth(TextureTarget target) {
        owner = new WeakReference<>(target);
        depth = target.getDepthTextureId();
    }

    private static boolean pinned(String id, String version) {
        var mods = LoadingModList.get();
        var file = mods == null ? null : mods.getModFileById(id);
        return file != null && file.getMods().stream().anyMatch(mod ->
                id.equals(mod.getModId()) && version.equals(mod.getVersion().toString()));
    }

    // Ars destroys the old target and assigns a new one on window resize.
    public static TextureTarget track(TextureTarget target) {
        current = target.getClass() == TextureTarget.class && target.useDepth
                && target.width > 1 && target.height > 1 && RenderSystem.isOnRenderThread()
                && Boolean.parseBoolean(System.getProperty("exilecraft.optimize.caveSwap", "true"))
                && pinned("ars_nouveau", "5.13.5") && pinned("neoforge", "21.1.267")
                ? new SkyDepth(target) : null;
        return target;
    }

    public static void beforeSky(boolean wanted) {
        var slot = current;
        if (slot == null || slot.small != wanted) return;
        var target = slot.owner.get();
        if (target == null || target.frameBufferId <= 0 || slot.depth <= 0
                || slot.depth != target.getDepthTextureId() || target.isStencilEnabled()
                || !slot.resizeAndKeepTracking(target, wanted)) current = null;
    }

    // Only track the target until its first wake. Keep full depth thereafter so
    // moving past the same blocks cannot trigger repeated driver allocations.
    private boolean resizeAndKeepTracking(TextureTarget target, boolean full) {
        RenderSystem.assertOnRenderThread();
        int draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = glGetInteger(GL_TEXTURE_BINDING_2D);
        int unpack = glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        try {
            GlStateManager._glBindFramebuffer(GL_DRAW_FRAMEBUFFER, target.frameBufferId);
            if (glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER, GL_DEPTH_ATTACHMENT,
                    GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME) != depth) return false;
            GlStateManager._bindTexture(depth);
            if (!full) {
                var caps = GL.getCapabilities();
                if ((caps.OpenGL42 || caps.GL_ARB_texture_storage)
                        && glGetTexParameteri(GL_TEXTURE_2D, org.lwjgl.opengl.GL42C.GL_TEXTURE_IMMUTABLE_FORMAT) != 0)
                    return false;
                if (!matches(target.width, target.height)
                        || glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_DEPTH_SIZE) <= 0) return false;
            }
            if (unpack != 0) glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
            // Keep the same texture and framebuffer names. A driver rejecting a smaller
            // attachment gets the original allocation back and no more transitions.
            if (!full && allocate(1, 1)) {
                small = true;
                return true;
            }
            if (!allocate(target.width, target.height))
                throw new IllegalStateException("Could not restore Sky Weave depth");
            return false;
        } finally {
            if (unpack != 0) glBindBuffer(GL_PIXEL_UNPACK_BUFFER, unpack);
            GlStateManager._bindTexture(texture);
            GlStateManager._glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
        }
    }

    private static boolean allocate(int width, int height) {
        GlStateManager._texImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT, width, height,
                0, GL_DEPTH_COMPONENT, GL_FLOAT, null);
        return matches(width, height) && glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE;
    }

    private static boolean matches(int width, int height) {
        return glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_WIDTH) == width
                && glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_HEIGHT) == height;
    }
}
