package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.rings.RingStructures;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Refuses a start of a structure held to another ring; the rules are {@link RingStructures}'. */
@Mixin(ChunkGenerator.class)
public abstract class RingStructureMixin {
    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void exileWilderness$holdToRing(CallbackInfoReturnable<Boolean> cir,
                                            @Local(argsOnly = true) StructureSet.StructureSelectionEntry entry,
                                            @Local(argsOnly = true) ChunkPos chunk) {
        if (RingStructures.refuses((ChunkGenerator) (Object) this, entry.structure(), chunk)) {
            cir.setReturnValue(false);
        }
    }
}
