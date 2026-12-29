package com.cybersicilian.exile_core.mixin.compat.sodium;

import com.cybersicilian.exile_core.client.perf.AtlasRows;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.mixin.core.render.texture.TextureAtlasAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Compensate for 15-bit terrain UV rounding once per pass on a shortened block atlas. */
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.shader.DefaultShaderInterface", remap = false)
abstract class AtlasBiasMixin {
    @ModifyArg(method = "setupState", index = 1, require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/gl/shader/uniform/GlUniformFloat2v;set(FF)V"))
    private static float exile$terrainV(float shrink, @Local TextureAtlasAccessor atlas) {
        int height = atlas.sodium$getHeight();
        if (height <= 0 || height > AtlasRows.MAX_HEIGHT || (height & 255) != 0 || Integer.bitCount(height) == 1)
            return shrink;
        // For integer row y, y * 32768 / height has reduced denominator dividing odd.
        // The furthest such value from an integer is (odd - 1) / (2 * odd).
        // Leave that much of Sodium's inward step plus one float ULP below 1.
        int odd = height >>> Integer.numberOfTrailingZeros(height);
        return shrink - (1f - 1f / odd) * 0x1p-16f - 0x1p-24f;
    }
}
