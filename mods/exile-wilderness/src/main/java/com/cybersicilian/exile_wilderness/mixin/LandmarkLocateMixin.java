package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.landmark.LandmarkLocate;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets /locate, explorer maps and eyes of ender find landmark-placed structures (see LandmarkLocate). */
@Mixin(ChunkGenerator.class)
public abstract class LandmarkLocateMixin {
    @Inject(method = "findNearestMapStructure", at = @At("RETURN"), cancellable = true)
    private void exile$landmarks(ServerLevel level, HolderSet<Structure> structures, BlockPos from, int radius,
                                 boolean skipKnown, CallbackInfoReturnable<Pair<BlockPos, Holder<Structure>>> cir) {
        Pair<BlockPos, Holder<Structure>> vanilla = cir.getReturnValue();
        Pair<BlockPos, Holder<Structure>> found = LandmarkLocate.nearest(level, structures, from, skipKnown, vanilla);
        if (found != vanilla) {
            cir.setReturnValue(found);
        }
    }
}
