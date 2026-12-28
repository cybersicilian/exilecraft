package com.cybersicilian.exile_core.mixin.compat.sodium;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Sodium 0.8.13 creates both arenas even when a region has very few populated sections. */
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion$DeviceResources", remap = false)
abstract class RegionBudgetMixin {
    @ModifyArg(method = "<init>", index = 1, require = 2, allow = 2, at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/gl/arena/GlBufferArena;<init>("
                    + "Lnet/caffeinemc/mods/sodium/client/gl/device/CommandList;II"
                    + "Lnet/caffeinemc/mods/sodium/client/gl/arena/staging/StagingBuffer;)V"))
    private static int exile$regionStart(int elements) {
        // Exact multiples of the original per-section estimate. Keep quads and triangles intact.
        if (elements != 193536 && elements != 96768) return elements;
        return elements / (Boolean.getBoolean("exilecraft.compact") ? 4 : 2);
    }
}
