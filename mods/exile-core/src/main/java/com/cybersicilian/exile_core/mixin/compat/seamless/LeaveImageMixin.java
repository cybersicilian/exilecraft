package com.cybersicilian.exile_core.mixin.compat.seamless;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The local icon worker closes its input in finally. Other exits have no worker. */
@Pseudo
@Mixin(targets = "com.minenash.seamless_loading_screen.OnLeaveHelper", remap = false)
abstract class LeaveImageMixin {
    @WrapMethod(method = "takeScreenShot", require = 1, allow = 1)
    private static void exile$save(Operation<Void> original, @Share("image") LocalRef<NativeImage> owned) {
        try {
            original.call();
        } finally {
            if (owned.get() != null) owned.get().close();
        }
    }

    @WrapOperation(method = "takeScreenShot", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Screenshot;takeScreenshot(Lcom/mojang/blaze3d/pipeline/RenderTarget;)Lcom/mojang/blaze3d/platform/NativeImage;"))
    private static NativeImage exile$capture(RenderTarget target, Operation<NativeImage> original,
                                              @Share("image") LocalRef<NativeImage> owned) {
        NativeImage image = original.call(target);
        owned.set(image);
        return image;
    }

    @WrapOperation(method = "takeScreenShot", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lcom/minenash/seamless_loading_screen/OnLeaveHelper;updateIcon(Ljava/io/File;Lcom/mojang/blaze3d/platform/NativeImage;)V"))
    private static void exile$handoff(File path, NativeImage image, Operation<Void> original,
                                       @Share("image") LocalRef<NativeImage> owned) {
        original.call(path, image);
        if (owned.get() == image) owned.set(null);
    }
}
