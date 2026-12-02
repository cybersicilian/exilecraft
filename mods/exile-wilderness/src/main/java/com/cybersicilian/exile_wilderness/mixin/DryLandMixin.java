package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.places.DryLand;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A land structure's start found on water is no start (see {@link DryLand}). After the structure's own test, so
 * chunk generation, /locate and the world map's forecast all see the same answer.
 */
@Mixin(Structure.class)
public abstract class DryLandMixin {
    @Inject(method = "findValidGenerationPoint", at = @At("RETURN"), cancellable = true)
    private void exileWilderness$dryLand(Structure.GenerationContext ctx,
                                         CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        Optional<Structure.GenerationStub> stub = cir.getReturnValue();
        if (stub.isPresent() && DryLand.refuses((Structure) (Object) this, ctx, stub.get().position())) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
