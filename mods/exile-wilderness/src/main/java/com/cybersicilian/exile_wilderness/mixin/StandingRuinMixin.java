package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.ruin.StandingRuins;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A structure that stands as a ruin is weathered as each of its chunks is laid, after its own pieces and its own
 * {@code afterPlace} have run (see {@link StandingRuins}, #2531). {@code require = 0}: a ruin that stands whole is a
 * look to fix, not a reason to stop the game.
 */
@Mixin(StructureStart.class)
public abstract class StandingRuinMixin {
    @Inject(method = "placeInChunk", at = @At("TAIL"), require = 0)
    private void exileWilderness$standsAsRuin(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                                              RandomSource random, BoundingBox box, ChunkPos chunk, CallbackInfo ci) {
        StructureStart self = (StructureStart) (Object) this;
        StandingRuins.weather(level, self.getStructure(), self.getPieces(), box);
    }
}
