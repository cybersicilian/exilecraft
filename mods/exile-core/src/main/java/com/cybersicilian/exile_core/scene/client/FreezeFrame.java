package com.cybersicilian.exile_core.scene.client;

import com.cybersicilian.exile_core.ui.client.SketchFrame;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * A held frame: while a cinematic holds, the world on screen stops on the frame it showed when the hold began, though
 * the game (sounds, the camera track, the world) runs on beneath it. Call {@link #hold} first thing in a cinematic's
 * GUI pass, when the main target holds only the finished world: the first held frame is copied aside, and every frame
 * after is drawn over the live world from that copy. What the cinematic draws after it (bars, cards, fades) is live.
 */
public final class FreezeFrame {
    @Nullable
    private static TextureTarget still;
    private static boolean held;
    private static final boolean SHARE = Boolean.getBoolean("exilecraft.optimize.shareTargets");

    private FreezeFrame() {}

    /** Holds the world's image this frame if {@code hold}, else lets it go. */
    public static void hold(GuiGraphics g, boolean hold) {
        if (!hold) {
            release();
            return;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        g.flush();
        boolean fits = still != null && still.width == main.width && still.height == main.height;
        if (held && fits) {
            copy(still, main);
        } else {
            // A new hold, or the window changed size under one: take the frame now on screen.
            if (still == null && SHARE) still = SketchFrame.takeIdle(main.width, main.height);
            if (still == null) still = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
            else if (still.width != main.width || still.height != main.height) still.resize(main.width, main.height, Minecraft.ON_OSX);
            copy(main, still);
            held = true;
        }
        main.bindWrite(false);
    }

    /** Lets any hold go: the next {@link #hold} takes a fresh frame. */
    public static void release() {
        held = false;
        // A sketch during the hold needed its own canvas. Keep both warm in that case.
        if (SHARE && still != null && SketchFrame.restoreIdle(still)) still = null;
    }

    static void disconnected() {
        held = false;
        if (still == null || !com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) return;
        still.destroyBuffers();
        still = null;
        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
    }

    private static void copy(RenderTarget from, RenderTarget to) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
    }
}
