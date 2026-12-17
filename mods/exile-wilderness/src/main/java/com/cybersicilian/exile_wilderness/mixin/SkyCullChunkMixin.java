package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.noise.SkyCull;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseSettings;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** A noise chunk's sky cull ({@link SkyCull}): its slices cut short and its surface scan started lower. */
@Mixin(NoiseChunk.class)
public abstract class SkyCullChunkMixin implements SkyCull.Holder {
    @Shadow @Final private NoiseSettings noiseSettings;
    @Shadow @Final private List<NoiseChunk.NoiseInterpolator> interpolators;
    @Shadow @Final private List<NoiseChunk.CacheAllInCell> cellCaches;
    @Shadow @Final private DensityFunction initialDensityNoJaggedness;
    @Shadow @Final private int firstNoiseX;
    @Shadow @Final private int firstNoiseZ;
    @Shadow @Final private int cellCountXZ;
    @Shadow @Final private int cellWidth;

    @Unique private SkyCull exile$sky;

    @Override
    public SkyCull exile$sky() {
        if (exile$sky == null) {
            // The constructor caches the whole density last, after any the router caches for itself
            exile$sky = new SkyCull(noiseSettings, cellCaches.getLast().noiseFiller, initialDensityNoJaggedness,
                    QuartPos.toBlock(firstNoiseX), QuartPos.toBlock(firstNoiseZ), cellCountXZ * cellWidth);
        }
        return exile$sky;
    }

    @Override
    public int exile$skyline() {
        return exile$sky == null ? Integer.MAX_VALUE : exile$sky.skyline();
    }

    @Override
    public void exile$trim(int cells) {
        for (NoiseChunk.NoiseInterpolator i : interpolators) {
            i.slice0 = new double[cellCountXZ + 1][cells + 1];
            i.slice1 = new double[cellCountXZ + 1][cells + 1];
        }
    }

    @ModifyExpressionValue(method = "computePreliminarySurfaceLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/NoiseSettings;height()I"))
    private int exile$scanFromTheLand(int height, @Local(argsOnly = true) long column) {
        return exile$sky == null ? height : exile$sky.scanned(ColumnPos.getX(column), ColumnPos.getZ(column));
    }
}
