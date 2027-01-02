package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.tank.TankFormation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.cybersicilian.exile_core.compat.create.tank.TierTankEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Stock redistribution is the only resize that takes liquid out of storage.
 * Hook that exact call, so reads, refits and external resizes cannot discard it. */
@Mixin(value = ConnectivityHandler.class, remap = false)
abstract class TankSplitMixin {
    /** In Create 6.0.10 the winning side and block count are locals 3 and 4.
     * This call only occurs on a change to an actual multiblock, never on
     * the hypothetical widths considered while exploring the neighborhood. */
    @Inject(method = "tryToFormNewMulti", at = @At(value = "INVOKE", target =
            "Lcom/simibubi/create/api/connectivity/ConnectivityHandler;splitMultiAndInvalidate(" +
            "Lnet/minecraft/world/level/block/entity/BlockEntity;" +
            "Lcom/simibubi/create/api/connectivity/ConnectivityHandler$SearchCache;Z)V"),
            cancellable = true, require = 1, allow = 1)
    private static void exile$checkBeforeSplit(CallbackInfoReturnable<Integer> result,
                                                @Local(argsOnly = true, index = 0) BlockEntity origin,
                                                @Local(index = 3) int side, @Local(index = 4) int blocks) {
        if (origin instanceof TierTankEntity tank && !TankFormation.accepts(tank, side, blocks))
            result.setReturnValue(0);
    }

    @WrapOperation(method = "splitMultiAndInvalidate", at = @At(value = "INVOKE", target =
            "Lcom/simibubi/create/foundation/blockEntity/IMultiBlockEntityContainer$Fluid;setTankSize(II)V"),
            require = 1, allow = 1)
    private static void exile$splitAfterCopy(IMultiBlockEntityContainer.Fluid store, int index, int blocks,
                                             Operation<Void> original) {
        original.call(store, index, blocks);
        if (index == 0 && blocks == 1 && store instanceof TierTankEntity tank)
            tank.handOffSplit();
    }
}
