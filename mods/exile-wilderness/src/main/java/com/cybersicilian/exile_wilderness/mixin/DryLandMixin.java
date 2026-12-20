package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.places.DryLand;
import com.cybersicilian.exile_wilderness.world.rings.ShrineSite;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Optional;
import java.util.function.Predicate;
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
    // Height surveys for village sites also ask Goety about nearby shrines. Never assemble an impossible one.
    @Inject(method = "findValidGenerationPoint", at = @At("HEAD"), cancellable = true)
    private void exileWilderness$skipInnerShrine(Structure.GenerationContext ctx,
                                                  CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        if (ShrineSite.excludesChunk((Structure) (Object) this, ctx)) cir.setReturnValue(Optional.empty());
    }

    @WrapOperation(method = "findValidGenerationPoint", at = @At(value = "INVOKE",
            target = "Ljava/util/Optional;filter(Ljava/util/function/Predicate;)Ljava/util/Optional;", remap = false))
    private Optional<Structure.GenerationStub> exileWilderness$mountain(Optional<Structure.GenerationStub> stub,
            Predicate<Structure.GenerationStub> vanilla, Operation<Optional<Structure.GenerationStub>> filter,
            Structure.GenerationContext ctx) {
        if (stub.isPresent() && ShrineSite.applies((Structure) (Object) this,
                ctx.chunkGenerator().getBiomeSource(), ctx.registryAccess())) {
            Predicate<Structure.GenerationStub> mountain = s -> ShrineSite.allows(ctx, s.position());
            return filter.call(stub, mountain);
        }
        return filter.call(stub, vanilla);
    }

    @Inject(method = "findValidGenerationPoint", at = @At("RETURN"), cancellable = true)
    private void exileWilderness$dryLand(Structure.GenerationContext ctx,
                                         CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        Optional<Structure.GenerationStub> stub = cir.getReturnValue();
        if (stub.isPresent() && DryLand.refuses((Structure) (Object) this, ctx, stub.get())) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
