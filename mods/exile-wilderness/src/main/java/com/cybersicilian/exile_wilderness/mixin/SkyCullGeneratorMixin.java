package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.noise.SkyCull;
import com.cybersicilian.exile_wilderness.world.wayworks.WayworksGenerator;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The noise fill stops at the sky cull's height ({@link SkyCull}), not the world's top. */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class SkyCullGeneratorMixin {
    @ModifyVariable(method = "doFill", argsOnly = true, ordinal = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/NoiseChunk;initializeForFirstCellX()V"))
    private int exile$fillToTheSky(int cells, @Local NoiseChunk noise, @Local(argsOnly = true) ChunkAccess chunk,
                                   @Local(argsOnly = true) StructureManager structures) {
        if (!exile$culls(noise)) {
            return cells;
        }
        ChunkPos at = chunk.getPos();
        int cut = ((SkyCull.Holder) noise).exile$sky().cells(at.getMinBlockX(), at.getMaxBlockX(), at.getMinBlockZ(),
                at.getMaxBlockZ(), SkyCull.built(structures, at), exile$self().getSeaLevel());
        if (cut >= cells) {
            return cells;
        }
        ((SkyCull.Holder) noise).exile$trim(cut);
        return cut;
    }

    @Unique
    private boolean exile$culls(NoiseChunk noise) {
        return SkyCull.ON && exile$self() instanceof WayworksGenerator && noise.getBlender() == Blender.empty();
    }

    @Unique
    private NoiseBasedChunkGenerator exile$self() {
        return (NoiseBasedChunkGenerator) (Object) this;
    }
}
