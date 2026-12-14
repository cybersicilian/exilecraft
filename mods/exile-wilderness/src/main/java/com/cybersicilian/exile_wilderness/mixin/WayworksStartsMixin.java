package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.wayworks.WayworksGenerator;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Filter the list at generation only. Locate, biome checks, weighted selection,
 * loaded starts, exclusions, structure vetoes and final placement stay native. */
@Mixin(ChunkGenerator.class)
public abstract class WayworksStartsMixin {
    @ModifyExpressionValue(method="createStructures", at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/chunk/ChunkGeneratorStructureState;possibleStructureSets()Ljava/util/List;"))
    private List<Holder<StructureSet>> exile$starts(List<Holder<StructureSet>> all,
            @Local(argsOnly=true) ChunkGeneratorStructureState state, @Local(argsOnly=true) ChunkAccess chunk) {
        return (Object)this instanceof WayworksGenerator generator
                ? generator.candidates(all,state.getLevelSeed(),chunk.getPos()) : all;
    }
}
