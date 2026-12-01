package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.AmbientBiomes;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's ambient-particle roll ({@code doAnimateTick}, ~1,300 random blocks a tick) skips its zoomed biome lookup
 * where {@link AmbientBiomes#quiet} proves that no biome the lookup could return has ambient particles, and hands back
 * a biome without any (the level's plains, as for an unloaded chunk) instead. The roll only reads the biome's ambient
 * particle, so the particles spawned and the random numbers drawn are the same; only the lookup is saved (about 6% of
 * the render thread in the 30 Nov smoothness run). Anywhere a nearby section holds an ash or spore biome, or a chunk
 * isn't loaded, vanilla looks it up as before.
 */
@Mixin(ClientLevel.class)
abstract class QuietAmbientBiomeMixin {
    @Unique
    private Holder<Biome> exile$silentBiome;
    @Unique
    private boolean exile$silentChecked;

    @WrapOperation(method = "doAnimateTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"))
    private Holder<Biome> exile$quietBiome(ClientLevel level, BlockPos pos, Operation<Holder<Biome>> original) {
        if (!exile$silentChecked) {
            Holder<Biome> plains = level.getUncachedNoiseBiome(0, 0, 0);
            exile$silentBiome = AmbientBiomes.silent(plains) ? plains : null;
            exile$silentChecked = true;
        }
        if (exile$silentBiome != null && AmbientBiomes.quiet(level, pos)) return exile$silentBiome;
        return original.call(level, pos);
    }
}
