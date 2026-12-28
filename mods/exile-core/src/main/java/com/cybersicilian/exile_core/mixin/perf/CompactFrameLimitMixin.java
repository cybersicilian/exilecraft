package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.CompactPacing;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A session ceiling like Compact's view cap, never overwriting options.txt or raising a lower limit. */
@Mixin(Minecraft.class)
abstract class CompactFrameLimitMixin {
    @ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"), require = 1)
    private int exile$sessionLimit(int original) {
        return CompactPacing.limit(original);
    }
}
