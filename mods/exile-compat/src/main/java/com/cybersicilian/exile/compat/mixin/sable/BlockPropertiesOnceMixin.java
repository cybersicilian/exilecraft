package com.cybersicilian.exile.compat.mixin.sable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sable writes its physics block properties into every block state of every listed block each time a server level
 * loads, so a world with ~20 dimensions does the same idempotent pass ~20 times (0.3-0.5 s each, #2261 item 13). The
 * definitions only change when the loader reads its data again ({@code apply} on a data reload), so the pass now runs
 * once per read: the first level after a load or {@code /reload} applies them, the rest skip.
 */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertiesDefinitionLoader",
        remap = false)
public abstract class BlockPropertiesOnceMixin {
    @Unique
    private volatile boolean exile_compat$applied;

    @Inject(method = "applyAll()V", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_compat$skipIfApplied(CallbackInfo ci) {
        if (exile_compat$applied) {
            ci.cancel();
        }
    }

    @Inject(method = "applyAll()V", at = @At("TAIL"), remap = false)
    private void exile_compat$markApplied(CallbackInfo ci) {
        exile_compat$applied = true;
    }

    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("TAIL"), remap = false)
    private void exile_compat$definitionsRead(CallbackInfo ci) {
        exile_compat$applied = false;
    }
}
