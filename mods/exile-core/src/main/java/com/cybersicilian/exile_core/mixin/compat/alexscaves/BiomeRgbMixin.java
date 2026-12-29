package com.cybersicilian.exile_core.mixin.compat.alexscaves;

import com.cybersicilian.exile_core.client.perf.BiomeColors;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keep all three biome getters live, including resource pack and weather color changes. */
@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.client.event.ClientEvents", remap = false, priority = 900)
abstract class BiomeRgbMixin {
    @Redirect(method = {"lambda$tickClient$8", "lambda$calculateBiomeFogColor$6", "lambda$calculateBiomeWaterFogColor$7"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;fromRGB24(I)Lnet/minecraft/world/phys/Vec3;"),
            require = 3, allow = 3)
    private static Vec3 exile$unpackBiomeColor(int rgb) {
        return BiomeColors.unpack(rgb);
    }
}
