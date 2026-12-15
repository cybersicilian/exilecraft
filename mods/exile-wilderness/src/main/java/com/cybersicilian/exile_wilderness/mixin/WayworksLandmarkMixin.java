package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.wayworks.CustomLayouts;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** These two optional mods have their own biome predicate and skip the base
 * findValidGenerationPoint path. Keep the predicate and the conquered flag. */
@Pseudo
@Mixin(targets={"twilightforest.world.components.structures.util.LandmarkStructure",
        "dev.worldgen.lithostitched.worldgen.structure.DelegatingStructure"},remap=false)
public abstract class WayworksLandmarkMixin {
    @Inject(method="findGenerationPoint",at=@At("HEAD"),cancellable=true,remap=false)
    private void wayworks$landmark(Structure.GenerationContext ctx,
            CallbackInfoReturnable<Optional<Structure.GenerationStub>> result) {
        var plan=CustomLayouts.plan((Structure)(Object)this,ctx);
        if (plan!=null) result.setReturnValue(plan);
    }
}
