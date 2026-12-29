package com.cybersicilian.exile_core.mixin.compat.alexscaves;

import com.cybersicilian.exile_core.client.perf.SkySample;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Alex's Caves 1.1.3 uses the same quart-coordinate blend for sky, light, water and fog. */
@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.level.biome.BiomeSampler", remap = false, priority = 900)
abstract class BiomeColorMixin {
    @Inject(method = "sampleBiomesVec3Quart", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private static void exile$biomeColor(LevelReader level, Vec3 point, @Coerce Object fetcher,
            CallbackInfoReturnable<Vec3> result) {
        if (point.getClass() != Vec3.class || !(fetcher instanceof BiomeColorAccess colors)) return;
        var biomes = level.getBiomeManager();
        result.setReturnValue(SkySample.blend(point, (x, y, z) -> colors.exile$color(biomes.getNoiseBiomeAtQuart(x, y, z))));
    }
}
