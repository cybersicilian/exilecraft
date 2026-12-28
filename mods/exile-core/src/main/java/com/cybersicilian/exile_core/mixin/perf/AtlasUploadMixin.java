package com.cybersicilian.exile_core.mixin.perf;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.lwjgl.opengl.GL11C;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Keep large atlas writes below the Apple Metal driver's high-memory transfer path. */
@Mixin(SpriteContents.class)
abstract class AtlasUploadMixin {
    @Shadow @Final int width;
    @Shadow @Final int height;

    @WrapWithCondition(method = "upload", require = 0, allow = 1, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/NativeImage;upload(IIIIIIIZZ)V"))
    private boolean exile$atlasRows(NativeImage image, int level, int x, int y, int skipX, int skipY,
            int w, int h, boolean mipmap, boolean close) {
        // 2048² and 2560² uploads triggered extra staging for thousands of later small sprites.
        // Leave subrectangles, strips, deferred uploads and ownership transfers with the renderer.
        if ((long) w * h <= 524288 || (long) width * height < 2048 * 2048 || close
                || w <= 0 || h <= 0 || w > 16384 || h > 16384 || skipX != 0 || skipY != 0
                || !Boolean.getBoolean("exilecraft.optimize.atlasUpload")
                || !RenderSystem.isOnRenderThread() || image.getWidth() != w || image.getHeight() != h
                || image.format() != NativeImage.Format.RGBA || !"Apple".equals(GL11C.glGetString(GL11C.GL_VENDOR)))
            return true;
        String driver = GL11C.glGetString(GL11C.GL_VERSION);
        if (driver == null || !driver.contains("Metal")) return true;

        int rows = 524288 / w; // At most 2 MiB of RGBA8 in a single transfer.
        try {
            for (int offset = 0; offset < h; offset += rows)
                image.upload(level, x, y + offset, 0, offset, w, Math.min(rows, h - offset), mipmap, false);
        } finally {
            // Match NativeImage._upload's state after the original full-image call.
            GlStateManager._pixelStore(GL11C.GL_UNPACK_SKIP_ROWS, 0);
        }
        return false;
    }
}
