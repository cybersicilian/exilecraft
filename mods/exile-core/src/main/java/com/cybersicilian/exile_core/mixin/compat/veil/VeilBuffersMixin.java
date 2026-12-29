package com.cybersicilian.exile_core.mixin.compat.veil;

import com.mojang.blaze3d.platform.GlStateManager;
import java.util.EnumMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import static org.lwjgl.opengl.GL21C.*;

/** Veil 4.3.2 only exposes or attaches a dynamic texture when its bit is active.
 * Keep all five IDs alive, expanding each backing image before the first consumer. */
@Mixin(targets = "foundry.veil.impl.client.render.dynamicbuffer.DynamicBufferManager", remap = false)
abstract class VeilBuffersMixin {
    @Shadow @Final private EnumMap<?, ?> dynamicBuffers;
    @Shadow private int activeBuffers;
    @Unique private int exile$width, exile$height, exile$resident;

    @Redirect(method = "<init>", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lfoundry/veil/impl/client/render/dynamicbuffer/DynamicBufferManager$DynamicBuffer;init(II)V"))
    private void exile$initialImage(@Coerce Object buffer, int width, int height) {
        exile$width = width;
        exile$height = height;
        ((VeilBufferAccess) buffer).exile$init(1, 1);
    }

    // A real resize already invalidates every image. This is the only time we shrink one.
    @Redirect(method = "resizeFramebuffers", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lfoundry/veil/impl/client/render/dynamicbuffer/DynamicBufferManager$DynamicBuffer;resize(II)V"))
    private void exile$resizeImage(@Coerce Object buffer, int width, int height) {
        exile$width = width;
        exile$height = height;
        exile$resident = activeBuffers;
        for (var entry : dynamicBuffers.entrySet()) {
            if (entry.getValue() != buffer) continue;
            boolean active = (activeBuffers & (1 << entry.getKey().ordinal())) != 0;
            ((VeilBufferAccess) buffer).exile$resize(active ? width : 1, active ? height : 1);
            return;
        }
        ((VeilBufferAccess) buffer).exile$resize(width, height);
    }

    // The combined mask has been published and old FBOs detached, but no shader has
    // been notified yet. Iris and unchanged masks return before this point.
    @Inject(method = "setActiveBuffers", require = 1, allow = 1, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lfoundry/veil/impl/client/render/dynamicbuffer/DynamicBufferManager;deleteFramebuffers()V"))
    private void exile$activateImages(CallbackInfoReturnable<Boolean> result) {
        int missing = activeBuffers & ~exile$resident;
        if (missing == 0) return;
        int texture = glGetInteger(GL_TEXTURE_BINDING_2D);
        int unpack = glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        try {
            if (unpack != 0) glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
            for (var entry : dynamicBuffers.entrySet()) {
                int bit = 1 << entry.getKey().ordinal();
                if ((missing & bit) == 0) continue;
                ((VeilBufferAccess) entry.getValue()).exile$resize(exile$width, exile$height);
                exile$resident |= bit;
            }
        } finally {
            GlStateManager._bindTexture(texture);
            if (unpack != 0) glBindBuffer(GL_PIXEL_UNPACK_BUFFER, unpack);
        }
    }
}
