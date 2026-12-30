package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.LineMeter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.FluidNetwork;
import com.simibubi.create.content.fluids.PipeConnection;
import java.util.Set;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FluidNetwork.class, remap = false)
abstract class FluidLineMixin {
    @Shadow Level world;
    @Shadow BlockFace start;
    @Shadow Set<BlockPos> visited;

    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private void exile$filter(BlockFace face, CallbackInfoReturnable<PipeConnection> result) {
        if (result.getReturnValue() != null && !LineMeter.pipeLink(world, face.getPos(), face.getConnectedPos()))
            result.setReturnValue(null);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private int exile$count(IFluidHandler sink, FluidStack fluid, IFluidHandler.FluidAction action, Operation<Integer> original) {
        int moved = original.call(sink, fluid, action);
        if (action.execute() && moved > 0) LineMeter.delivered(world, start.getPos(), visited, moved);
        return moved;
    }
}
