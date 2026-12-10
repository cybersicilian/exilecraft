package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.globe.GlobeThinned;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Thins the tagged structure sets on the ball whatever their placement type (GlobeThinned, #1628): a candidate chunk
 * vanilla's frequency kept is kept again with probability k. Other placements pass untouched.
 */
@Mixin(StructurePlacement.class)
public abstract class GlobeThinnedMixin {
    @Shadow
    protected abstract int salt();

    @Inject(method = "applyAdditionalChunkRestrictions", at = @At("RETURN"), cancellable = true)
    private void exile$thinOnBall(int x, int z, long seed, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !GlobeThinned.keep((StructurePlacement) (Object) this, salt(), x, z, seed)) {
            cir.setReturnValue(false);
        }
    }
}
