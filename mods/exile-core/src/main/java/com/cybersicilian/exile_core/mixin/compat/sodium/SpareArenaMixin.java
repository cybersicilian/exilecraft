package com.cybersicilian.exile_core.mixin.compat.sodium;

import com.cybersicilian.exile_core.client.perf.SpareBuffers;
import java.util.Collection;
import com.cybersicilian.exile_core.client.perf.CompactPacing;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlMutableBuffer;
import net.caffeinemc.mods.sodium.client.gl.device.CommandList;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sodium 0.8.13 owns the active arenas. Trim only its detached spare list after the batch completes. */
@Mixin(value = RenderRegionManager.class, remap = false)
abstract class SpareArenaMixin {
    @Inject(method = "uploadResults(Lnet/caffeinemc/mods/sodium/client/gl/device/CommandList;Ljava/util/Collection;)V",
            at = @At("RETURN"))
    private void exile$afterBatch(CommandList commands, Collection<?> batch, CallbackInfo ci) {
        if (batch.isEmpty()) return;
        long normal = 12L << 20;
        exile$trim(commands, normal);
        long limit = CompactPacing.cacheBudget(normal);
        if (limit < normal) exile$trim(commands, limit);
    }

    @Inject(method = "delete", at = @At("RETURN"))
    private void exile$closeArena(CommandList commands, CallbackInfo ci) {
        exile$trim(commands, 0);
    }

    @Unique
    private static void exile$trim(CommandList commands, long budget) {
        int count = SpareBuffers.trim(SpareArenaAccess.exile$free(), budget,
                GlMutableBuffer::getSize, buffer -> {
                    long bytes = buffer.getSize();
                    commands.deleteBuffer(buffer);
                    if (budget > 0 && budget < (12L << 20)) CompactPacing.deletedSpare(bytes);
                });
        SpareArenaAccess.exile$count(count);
    }
}
