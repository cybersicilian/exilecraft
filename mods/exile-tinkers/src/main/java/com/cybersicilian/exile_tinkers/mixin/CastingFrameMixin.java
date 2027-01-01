package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.forge.WorkshopShapes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity;

/** Validate the supporting flask at pour start, including simulated fills. Leave a paid pour recoverable. */
@Mixin(value = CastingBlockEntity.class, remap = false)
abstract class CastingFrameMixin {
    @Inject(method = "initNewCasting", at = @At("HEAD"), cancellable = true)
    private void exile_tinkers$flask(FluidStack fluid, IFluidHandler.FluidAction action,
                                     CallbackInfoReturnable<Integer> cir) {
        CastingBlockEntity basin = (CastingBlockEntity) (Object) this;
        if (!basin.getItem(0).is(WorkshopShapes.OVERSIZE) && !basin.getItem(1).is(WorkshopShapes.OVERSIZE)) return;
        var level = basin.getLevel();
        var pos = basin.getBlockPos();
        var brick = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("tconstruct:scorched_bricks"));
        if (level == null || brick.isEmpty()) {
            cir.setReturnValue(0);
            return;
        }
        // Four corner posts and a plinth. The sides remain accessible to a pump and a funnel.
        for (var foot : java.util.List.of(pos.below(), pos.offset(-1, 0, -1), pos.offset(1, 0, -1),
                pos.offset(-1, 0, 1), pos.offset(1, 0, 1))) {
            if (!level.hasChunkAt(foot) || !level.getBlockState(foot).is(brick.get())) {
                cir.setReturnValue(0);
                return;
            }
        }
    }
}
