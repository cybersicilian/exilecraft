package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.structure.StructureVetoes;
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
 * The vetoes reach the structure searches too: /locate, explorer maps and every other search ask the structure check
 * whether a start could stand in an unloaded chunk; it answers no where {@link StructureVetoes} refuses one, so they
 * skip the spot instead of naming it (#763, #1683).
 */
@Mixin(StructureCheck.class)
public abstract class StructureVetoCheckMixin {
    @Shadow @Final private ChunkGenerator chunkGenerator;
    @Shadow @Final private RegistryAccess registryAccess;

    @Inject(method = "canCreateStructure", at = @At("HEAD"), cancellable = true)
    private void exileCore$veto(ChunkPos chunk, Structure structure, CallbackInfoReturnable<Boolean> cir) {
        if (StructureVetoes.refuses(chunkGenerator,
                registryAccess.registryOrThrow(Registries.STRUCTURE).wrapAsHolder(structure), chunk)) {
            cir.setReturnValue(false);
        }
    }
}
