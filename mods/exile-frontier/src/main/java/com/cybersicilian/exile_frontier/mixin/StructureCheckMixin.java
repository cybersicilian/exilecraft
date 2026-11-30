package com.cybersicilian.exile_frontier.mixin;

import com.cybersicilian.exile_frontier.foundry.FoundryClearing;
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
 * The Foundry clearing reaches the structure searches too. /locate, explorer maps and every other
 * search ask the structure check whether a start could stand in an unloaded chunk; it answers no where {@link FoundryClearing}
 * refuses one, so they skip the spot instead of naming it (#763).
 */
@Mixin(StructureCheck.class)
public abstract class StructureCheckMixin {
    @Shadow @Final private ChunkGenerator chunkGenerator;
    @Shadow @Final private RegistryAccess registryAccess;

    @Inject(method = "canCreateStructure", at = @At("HEAD"), cancellable = true)
    private void exileFrontier$keepClear(ChunkPos chunk, Structure structure, CallbackInfoReturnable<Boolean> cir) {
        if (FoundryClearing.refuses(chunkGenerator, registryAccess.registryOrThrow(Registries.STRUCTURE).wrapAsHolder(structure), chunk)) {
            cir.setReturnValue(false);
        }
    }
}
