package com.cybersicilian.exile_core.mixin.compat.geckolib;

import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys.PackedGeometry;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.cache.object.GeoBone;

/** GeckoLib 4.9.5. Only the three public getter/setter pairs access these fields after construction. */
@Mixin(value = GeoBone.class, remap = false)
abstract class DeferredBoneMixin implements PackedGeometry.DeferredBone {
    @Shadow @Final @Mutable private Matrix4f modelSpaceMatrix;
    @Shadow @Final @Mutable private Matrix4f localSpaceMatrix;
    @Shadow @Final @Mutable private Matrix4f worldSpaceMatrix;
    @Unique private volatile boolean exile$deferred;

    // Called once on the built-in bake before publication. Leave worldSpaceNormal alone:
    // its setter replaces the reference, unlike these three setters which write into it.
    @Override public void exile$deferMatrices() {
        if ((modelSpaceMatrix.properties() & localSpaceMatrix.properties() & worldSpaceMatrix.properties()
                & Matrix4fc.PROPERTY_IDENTITY) == 0) return;
        modelSpaceMatrix = localSpaceMatrix = worldSpaceMatrix = null;
        exile$deferred = true;
    }

    @Inject(method = {"getModelSpaceMatrix", "getLocalSpaceMatrix", "getWorldSpaceMatrix"},
            at = @At("HEAD"), require = 3, allow = 3)
    private void exile$beforeRead(CallbackInfoReturnable<Matrix4f> info) {
        if (exile$deferred) exile$restoreMatrices();
    }

    @Inject(method = {"setModelSpaceMatrix", "setLocalSpaceMatrix", "setWorldSpaceMatrix"},
            at = @At("HEAD"), require = 3, allow = 3)
    private void exile$beforeWrite(CallbackInfo info) {
        if (exile$deferred) exile$restoreMatrices();
    }

    @Unique private synchronized void exile$restoreMatrices() {
        if (!exile$deferred) return;
        modelSpaceMatrix = new Matrix4f();
        localSpaceMatrix = new Matrix4f();
        worldSpaceMatrix = new Matrix4f();
        exile$deferred = false;
    }
}
