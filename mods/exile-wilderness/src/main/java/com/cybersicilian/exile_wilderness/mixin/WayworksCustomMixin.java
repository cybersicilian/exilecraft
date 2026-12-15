package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.wayworks.CustomLayouts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Match both generation and prediction without replacing the registered
 * structure, biome predicate, afterPlace or its piece deserializers. */
@Mixin(Structure.class)
public abstract class WayworksCustomMixin {
    @WrapOperation(method="findValidGenerationPoint", at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/levelgen/structure/Structure;findGenerationPoint(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;)Ljava/util/Optional;"))
    private Optional<Structure.GenerationStub> wayworks$layout(Structure structure, Structure.GenerationContext ctx,
            Operation<Optional<Structure.GenerationStub>> original) {
        var result=CustomLayouts.plan(structure,ctx);
        return result==null ? original.call(structure,ctx) : result;
    }
}
