package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A machine's paid storage cannot acquire an unfitted second half. */
@Mixin(ChestBlock.class)
abstract class KeptChestMixin {
    @Inject(method="candidatePartnerFacing",at=@At("RETURN"),cancellable=true)
    private void exile$partner(BlockPlaceContext context,Direction side,CallbackInfoReturnable<Direction> result) {
        if (result.getReturnValue()!=null && context.getLevel() instanceof ServerLevel level
                && KeptStores.claimed(level,context.getClickedPos().relative(side))) result.setReturnValue(null);
    }

    @Inject(method="updateShape",at=@At("RETURN"),cancellable=true)
    private void exile$single(BlockState current, Direction side, BlockState neighbor, LevelAccessor world,
                              BlockPos at, BlockPos near, CallbackInfoReturnable<BlockState> result) {
        var state=result.getReturnValue();
        if (world instanceof ServerLevel level && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE
                && (KeptStores.claimed(level,at)
                || KeptStores.claimed(level,at.relative(ChestBlock.getConnectedDirection(state)))))
            result.setReturnValue(state.setValue(ChestBlock.TYPE,ChestType.SINGLE));
    }
}
