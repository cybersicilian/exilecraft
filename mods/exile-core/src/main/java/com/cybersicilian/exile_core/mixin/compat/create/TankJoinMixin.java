package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.tank.TierTankEntity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only affect a loaded higher grade above its new limits in a formation search.
 * Never hide the controller during a split or an ordinary capability query. */
@Mixin(targets = "com.simibubi.create.api.connectivity.ConnectivityHandler$SearchCache", remap = false)
abstract class TankJoinMixin {
    @Inject(method = "getOrCache", at = @At("RETURN"), cancellable = true, require = 1)
    private void exile$drainFirst(BlockEntityType<?> type, BlockGetter world, BlockPos at,
                                 CallbackInfoReturnable<Optional<BlockEntity>> result) {
        if (result.getReturnValue().orElse(null) instanceof TierTankEntity tank && tank.isolated())
            result.setReturnValue(Optional.empty());
    }
}
