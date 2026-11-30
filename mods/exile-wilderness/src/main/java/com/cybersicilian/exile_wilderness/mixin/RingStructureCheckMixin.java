package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.rings.RingStructures;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ring holds reach the structure searches too. /locate, explorer maps and every other
 * search ask the structure check whether a start could stand in an unloaded chunk; it answers no where {@link RingStructures}
 * refuses one, so they skip the spot instead of naming it (#763).
 */
@Mixin(StructureCheck.class)
public abstract class RingStructureCheckMixin {
    @Shadow @Final private ChunkGenerator chunkGenerator;
    @Shadow @Final private RegistryAccess registryAccess;

    @Inject(method = "canCreateStructure", at = @At("HEAD"), cancellable = true)
    private void exileWilderness$holdToRing(ChunkPos chunk, Structure structure, CallbackInfoReturnable<Boolean> cir) {
        if (RingStructures.refuses(chunkGenerator, registryAccess.registryOrThrow(Registries.STRUCTURE).wrapAsHolder(structure), chunk)) {
            cir.setReturnValue(false);
        }
    }
}
