package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.structure.StructureVetoes;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Refuses a structure start any registered {@link StructureVetoes} rule refuses, before it is tried. */
@Mixin(ChunkGenerator.class)
public abstract class StructureVetoMixin {
    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void exileCore$veto(CallbackInfoReturnable<Boolean> cir,
                                @Local(argsOnly = true) StructureSet.StructureSelectionEntry entry,
                                @Local(argsOnly = true) ChunkPos chunk) {
        if (StructureVetoes.refuses((ChunkGenerator) (Object) this, entry.structure(), chunk)) {
            cir.setReturnValue(false);
        }
    }
}
