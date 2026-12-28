package com.cybersicilian.exile_core.mixin.compat.iris;

import com.cybersicilian.exile_core.client.perf.SkySample;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.CubicSampler;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Use the supplied sky fetcher and exactly the original blend order. Yield to higher-priority sky redirects. */
@Mixin(value = ClientLevel.class, priority = 900)
abstract class CompactSkyMixin {
    @Redirect(method = "getSkyColor(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/CubicSampler;gaussianSampleVec3("
                    + "Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/util/CubicSampler$Vec3Fetcher;)Lnet/minecraft/world/phys/Vec3;"),
            require = 0, allow = 1)
    private Vec3 exile$skyBlend(Vec3 point, CubicSampler.Vec3Fetcher colors) {
        return SkySample.blend(point, colors);
    }
}
