package com.cybersicilian.exile_core.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tide's void gate and rod checks still run. Only extend its surface to unusual Reach liquids. */
@Pseudo
@Mixin(targets = "com.li64.tide.data.fishing.mediums.VoidMedium", remap = false)
abstract class ReachFishingMixin {
    @Unique
    private static float exile$surface(Level level, BlockPos pos) {
        var id = level.dimension().location();
        if (!id.getNamespace().equals("exile_frontier")) return 0;
        switch (id.getPath()) {
            case "strikefields", "glassmelt", "long_noon", "stillwork" -> {
                if (!level.hasChunkAt(pos)) return 0;
                var fluid = level.getFluidState(pos);
                if (fluid.isEmpty() || fluid.is(FluidTags.WATER) || fluid.is(FluidTags.LAVA)) return 0;
                return fluid.getHeight(level,pos);
            }
            default -> { return 0; }
        }
    }

    @Inject(method="getHeight", at=@At("RETURN"), cancellable=true)
    private void exile$height(@Coerce Object hook, CallbackInfoReturnable<Float> ci) {
        if (ci.getReturnValueF() <= 0 && hook instanceof Entity entity) {
            float surface = exile$surface(entity.level(),entity.blockPosition());
            if (surface > 0) ci.setReturnValue(surface);
        }
    }

    @Inject(method="isAt", at=@At("RETURN"), cancellable=true)
    private void exile$medium(BlockPos pos, ServerLevel level, CallbackInfoReturnable<Boolean> ci) {
        if (!ci.getReturnValueZ() && exile$surface(level,pos)>0) ci.setReturnValue(true);
    }
}
